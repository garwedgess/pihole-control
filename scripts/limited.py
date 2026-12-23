#!/usr/bin/env python3
"""Runs builds, tests, emulators and test Pi-holes without disturbing other services on the same machine.

    scripts/limited.py check                     Is there room to start?
    scripts/limited.py gradle <arguments>        One Gradle build in a container that is removed afterwards
    scripts/limited.py lab-up [--emulator]       Two disposable Pi-holes, and an emulator if asked for
    scripts/limited.py watch -- <command>        A command on this machine, for example a test script using the lab
    scripts/limited.py lab-down                  Removes the lab

One workload runs at a time. Everything has hard limits on memory and processor time. A watchdog stops this project's
containers, and nothing else, when the machine gets into trouble. After that it refuses to start anything until
someone has read the report and deleted it. The rules and the reasons are in docs/development/resource-limits.md.
"""
import contextlib
import datetime
import fcntl
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import threading

GIB = 1024 ** 3
PROJECT = pathlib.Path(__file__).resolve().parent.parent
STATE = pathlib.Path.home() / ".cache" / "pihole-control-dev"
TRIP_REPORT = STATE / "STOPPED-read-me.json"
LABEL = "pihole-control-dev=true"
NETWORK = "pihole-control-dev"
BUILD_IMAGE = os.environ.get("PIHOLE_DEV_BUILD_IMAGE", "pihole-control-android-build:local")
EMULATOR_IMAGE = os.environ.get("PIHOLE_DEV_EMULATOR_IMAGE", "pihole-control-android-emu:local")
PIHOLE_IMAGE = os.environ.get("PIHOLE_DEV_PIHOLE_IMAGE", "mpgirro/docker-pihole-unbound:2026.11.0")

# Processor threads that this project may use. All others stay free for everything else.
PROCESSORS = os.environ.get("PIHOLE_DEV_PROCESSORS", "16-19")
MEMORY = {"gradle": 6 * GIB, "emulator": 5 * GIB, "pihole": GIB // 4, "watch": GIB}
GRADLE_PROPERTIES = """\
org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8
kotlin.daemon.jvmargs=-Xmx1536m
org.gradle.workers.max=2
org.gradle.parallel=false
"""

# Conditions to start.
HEADROOM_TO_START = 6 * GIB  # must stay available after the workload has used its full limit
FREE_DISK_TO_START = 30 * GIB
# Conditions to stop.
LOWEST_AVAILABLE_MEMORY = 5 * GIB
LOWEST_FREE_DISK = 20 * GIB
HIGHEST_LOAD = 60
HIGHEST_USE_OF_OTHER_PROCESSORS = 0.85
HIGHEST_SWAP_PAGES_PER_SECOND = 2000
SAMPLE_SECONDS = 5
SAMPLES_BEFORE_STOPPING = 6  # for load, processors and swap, which have harmless peaks


def main():
    command, arguments = (sys.argv[1], sys.argv[2:]) if len(sys.argv) > 1 else ("help", [])
    STATE.mkdir(parents=True, exist_ok=True)
    if command == "check":
        require_room_for(MEMORY["gradle"])
        print("Room to start:", describe(read_host()))
    elif command == "gradle":
        sys.exit(run_gradle(arguments))
    elif command == "lab-up":
        lab_up(with_emulator="--emulator" in arguments)
    elif command == "watch":
        sys.exit(run_watched_command(arguments[1:] if arguments[:1] == ["--"] else arguments))
    elif command == "lab-down":
        remove_own_containers()
        docker("network", "rm", NETWORK, check=False)
    else:
        sys.exit(__doc__)


# Workloads

def run_gradle(arguments):
    source = pathlib.Path(os.environ.get("PIHOLE_DEV_SOURCE", PROJECT))
    workspace, home, output = (STATE / name for name in ("workspace", "home", "output"))
    for directory in (workspace, home / "gradle", output):
        directory.mkdir(parents=True, exist_ok=True)
    with only_workload():
        if own_containers():
            sys.exit("The lab is running. Remove it first: scripts/limited.py lab-down")
        require_room_for(MEMORY["gradle"])
        copy_project(source, workspace)
        (home / "gradle" / "gradle.properties").write_text(GRADLE_PROPERTIES)
        signing = [option for name in os.environ if name.startswith("RELEASE_KEY") for option in ("--env", name)]
        command = [
            "docker", "run", "--rm", "--name", "pihole-control-dev-gradle", *limits("gradle", processors=4),
            "--user", f"{os.getuid()}:{os.getgid()}",
            "--env", "HOME=/home/dev", "--env", "GRADLE_USER_HOME=/home/dev/gradle", *signing,
            "--volume", f"{workspace}:/workspace", "--volume", f"{home}:/home/dev", "--volume", f"{output}:/output",
            "--workdir", "/workspace", "--entrypoint", "./gradlew", BUILD_IMAGE, "--console=plain", *arguments,
        ]
        return run_with_watchdog(command, " ".join(arguments))


def lab_up(with_emulator):
    with only_workload():
        require_room_for(2 * MEMORY["pihole"] + (MEMORY["emulator"] if with_emulator else 0))
        # Internal: neither the test Pi-holes nor the emulator can reach the home network or the internet.
        docker("network", "create", "--internal", "--label", LABEL, NETWORK, check=False)
        for name in ("a", "b"):
            docker(
                "run", "--detach", "--name", f"pihole-control-dev-{name}", *limits("pihole", processors=1),
                "--network", NETWORK, "--env", "FTLCONF_dns_listeningMode=all",
                # Pi-hole only starts once these names resolve; its download of the block list then fails at once.
                "--add-host", "github.com:127.0.0.1", "--add-host", "raw.githubusercontent.com:127.0.0.1",
                PIHOLE_IMAGE,
            )
        if with_emulator:
            (STATE / "output").mkdir(exist_ok=True)
            docker(
                "run", "--detach", "--name", "pihole-control-dev-emulator", *limits("emulator", processors=4),
                "--network", NETWORK, "--device", "/dev/kvm", "--group-add", str(os.stat("/dev/kvm").st_gid),
                "--volume", f"{STATE / 'output'}:/output", "--volume", f"{PROJECT / 'scripts'}:/scripts:ro",
                "--entrypoint", "bash", EMULATOR_IMAGE, "/scripts/start-emulator.sh",
            )


def run_watched_command(command):
    with only_workload():
        limited = [
            "systemd-run", "--user", "--scope", "--quiet", "--property", f"MemoryMax={MEMORY['watch']}",
            "--property", "MemorySwapMax=0", "--property", "CPUQuota=100%", "--property", "CPUWeight=10", "--", *command,
        ]
        return run_with_watchdog(limited, " ".join(command))


def limits(kind, processors):
    memory = str(MEMORY[kind])
    return [
        "--label", LABEL, "--memory", memory, "--memory-swap", memory, "--cpus", str(processors),
        "--cpuset-cpus", PROCESSORS, "--cpu-shares", "64", "--pids-limit", "3000",
        # If the machine does run out of memory, the kernel ends these processes before any other service.
        "--oom-score-adj", "1000", "--restart", "no",
    ]


def copy_project(source, workspace):
    """Copies what git knows about and leaves build output alone, so that Gradle can reuse it."""
    listing = subprocess.check_output(["git", "-C", source, "ls-files", "-co", "--exclude-standard", "-z"], text=True)
    wanted = {path for path in listing.split("\0") if path and (source / path).is_file()}
    for directory, directories, files in os.walk(workspace):
        directories[:] = [name for name in directories if name not in ("build", ".gradle", ".kotlin")]
        for file in files:
            path = pathlib.Path(directory, file)
            if str(path.relative_to(workspace)) not in wanted:
                path.unlink()
    for path in wanted:
        original, copy = source / path, workspace / path
        if not copy.exists() or original.read_bytes() != copy.read_bytes():
            copy.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy(original, copy)


# Guards

@contextlib.contextmanager
def only_workload():
    if TRIP_REPORT.exists():
        sys.exit(f"The watchdog stopped an earlier workload. Read {TRIP_REPORT}, and delete it to go on.")
    with open(STATE / "lock", "w") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            sys.exit("Another workload of this project is running. Only one may run at a time.")
        yield


def require_room_for(memory):
    host = read_host()
    problems = []
    if host["available_memory"] < memory + HEADROOM_TO_START:
        problems.append(f"needs {(memory + HEADROOM_TO_START) / GIB:.1f} GiB of available memory")
    if host["free_disk"] < FREE_DISK_TO_START:
        problems.append(f"needs {FREE_DISK_TO_START / GIB:.0f} GiB of free disk")
    if host["load"] > HIGHEST_LOAD / 2:
        problems.append(f"needs a load below {HIGHEST_LOAD // 2}")
    if problems:
        sys.exit(f"Not started: {', '.join(problems)}. Now: {describe(host)}")


def run_with_watchdog(command, title):
    services = other_services()
    finished = threading.Event()
    tripped = []
    process = subprocess.Popen(command)

    def watch():
        reason = watch_host(services, finished, title)
        if reason:
            tripped.append(reason)
            process.terminate()
            stop_own_containers()

    watcher = threading.Thread(target=watch)
    watcher.start()
    try:
        exit_code = process.wait()
    except KeyboardInterrupt:
        process.terminate()
        stop_own_containers()
        exit_code = 130
    finally:
        finished.set()
        watcher.join()
    if tripped:
        print(f"STOPPED BY THE WATCHDOG: {tripped[0]}. See {TRIP_REPORT}", file=sys.stderr)
        return 75
    return exit_code


def watch_host(services, finished, title):
    """Returns why the workload has to stop, or None when it finished by itself. Stops it if watching fails."""
    samples = []
    counts = {}
    previous = read_host()
    with open(STATE / "watchdog.jsonl", "a") as log:
        while not finished.wait(SAMPLE_SECONDS):
            try:
                host = read_host()
                sample = take_sample(previous, host, title)
                reason = immediate_problem(host) or problem_of(services)
            except Exception as error:  # a watchdog that cannot see must not let the workload go on
                sample, reason = {"error": repr(error)}, "the watchdog could not read the machine"
            previous = host
            samples.append(sample)
            print(json.dumps(sample), file=log, flush=True)
            reason = reason or lasting_problem(sample, counts)
            if reason:
                TRIP_REPORT.write_text(json.dumps({"reason": reason, "last_samples": samples[-24:]}, indent=2) + "\n")
                return reason
    return None


def take_sample(previous, host, title):
    return {
        "time": datetime.datetime.now().isoformat(timespec="seconds"),
        "workload": title,
        "available_memory_gib": round(host["available_memory"] / GIB, 1),
        "load": host["load"],
        "other_processors_used": round(use_of_other_processors(previous, host), 2),
        "swap_pages_per_second": round((host["swap_pages"] - previous["swap_pages"]) / SAMPLE_SECONDS),
        "free_disk_gib": round(host["free_disk"] / GIB),
        "own_memory_gib": round(own_memory() / GIB, 1),
    }


def immediate_problem(host):
    if host["available_memory"] < LOWEST_AVAILABLE_MEMORY:
        return "little memory available"
    if host["free_disk"] < LOWEST_FREE_DISK:
        return "little free disk space"
    return None


def lasting_problem(sample, counts):
    too_high = {
        "load": sample["load"] > HIGHEST_LOAD,
        "use of the other processors": sample["other_processors_used"] > HIGHEST_USE_OF_OTHER_PROCESSORS,
        "swapping": sample["swap_pages_per_second"] > HIGHEST_SWAP_PAGES_PER_SECOND,
    }
    for name, is_too_high in too_high.items():
        counts[name] = counts.get(name, 0) + 1 if is_too_high else 0
        if counts[name] >= SAMPLES_BEFORE_STOPPING:
            return f"lasting high {name}"
    return None


# Reading the machine. Nothing here changes anything.

def read_host():
    memory = dict(re.findall(r"(\w+):\s+(\d+) kB", pathlib.Path("/proc/meminfo").read_text()))
    events = dict(re.findall(r"^(\w+) (\d+)$", pathlib.Path("/proc/vmstat").read_text(), re.M))
    processors = re.findall(r"^cpu(\d+) (.*)$", pathlib.Path("/proc/stat").read_text(), re.M)
    return {
        "available_memory": int(memory["MemAvailable"]) * 1024,
        "load": float(pathlib.Path("/proc/loadavg").read_text().split()[0]),
        "swap_pages": int(events["pswpin"]) + int(events["pswpout"]),
        "free_disk": shutil.disk_usage(STATE).free,
        "processors": {int(number): [int(value) for value in times.split()] for number, times in processors},
    }


def use_of_other_processors(before, after):
    first, last = (int(number) for number in PROCESSORS.split("-"))
    busy = total = 0
    for number, times in after["processors"].items():
        if first <= number <= last:
            continue
        spent = [now - then for now, then in zip(times[:8], before["processors"][number])]
        total += sum(spent)
        busy += sum(spent) - spent[3] - spent[4]  # idle and waiting for the disk
    return busy / total if total else 0


def other_services():
    """Containers of others that have been running for at least an hour. Short-lived ones come and go all the time."""
    return {
        identifier: {"name": name, "was_unhealthy": "(unhealthy)" in status}
        for identifier, (name, status) in running_containers().items()
        if re.match(r"Up (About an hour|\d+ (hours|days|weeks|months))", status)
    }


def problem_of(services):
    running = running_containers()
    running_names = {name for name, _ in running.values()}
    for identifier, service in services.items():
        name, status = running.get(identifier, (service["name"], None))
        if status is None:
            # A new container under the same name is a deployment by someone else, not a failure.
            if name not in running_names:
                return f"container {name} is gone"
        elif re.match(r"Up (Less than|\d+ seconds?|About a minute)", status):
            return f"container {name} was restarted"
        elif "(unhealthy)" in status and not service["was_unhealthy"]:
            return f"container {name} became unhealthy"
    return None


def running_containers():
    listing = docker("ps", "--no-trunc", "--format", '{{.ID}}|{{.Names}}|{{.Status}}|{{.Label "pihole-control-dev"}}')
    rows = (line.split("|") for line in listing.splitlines())
    return {identifier: (name, status) for identifier, name, status, own in rows if own != "true"}


def describe(host):
    return (
        f"{host['available_memory'] / GIB:.1f} GiB memory available, load {host['load']}, "
        f"{host['free_disk'] / GIB:.0f} GiB disk free"
    )


# This project's own containers

def own_containers():
    return docker("ps", "--all", "--quiet", "--no-trunc", "--filter", f"label={LABEL}").split()


def own_memory():
    used = 0
    for identifier in own_containers():
        with contextlib.suppress(OSError):
            group = pathlib.Path(f"/sys/fs/cgroup/system.slice/docker-{identifier}.scope")
            used += int((group / "memory.current").read_text())
    return used


def stop_own_containers():
    if own_containers():
        docker("stop", "--time", "5", *own_containers(), check=False)


def remove_own_containers():
    if own_containers():
        docker("rm", "--force", "--volumes", *own_containers())


def docker(*arguments, check=True):
    return subprocess.run(["docker", *arguments], check=check, stdout=subprocess.PIPE, text=True).stdout


if __name__ == "__main__":
    main()
