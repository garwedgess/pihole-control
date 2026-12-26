#!/usr/bin/env python3
"""Runs builds, tests, emulators and test Pi-holes without disturbing other services on the same machine.

    scripts/limited.py check                     Is there room to start?
    scripts/limited.py gradle <arguments>        One Gradle build in a container that is removed afterwards
    scripts/limited.py lab-up [--emulator]       Two disposable Pi-holes, and an emulator if asked for
    scripts/limited.py watch -- <command>        A command on this machine, for example a test script using the lab
    scripts/limited.py lab-down                  Removes the lab
    scripts/limited.py stops                     The watchdog stops that wait for the owner
    scripts/limited.py acknowledge <identifier>  For the owner only: allows work again after a stop

One workload runs at a time, also across the projects that share the lock. Everything has hard limits on memory and
processor time. A watchdog stops this project's work, and nothing else, when the machine gets into trouble. After that
nothing starts until the owner has acknowledged the stop. Rules and reasons: docs/development/resource-limits.md.

Exit status 75: something else is running, try later. 77: a watchdog stop waits for the owner, do not try again.
"""
import contextlib
import datetime
import fcntl
import json
import os
import pathlib
import re
import shutil
import signal
import subprocess
import sys
import threading
import time

import disposable
import shared_lock
import watchdog_incidents

GIB = 1024 ** 3
PROJECT = pathlib.Path(__file__).resolve().parent.parent
STATE = pathlib.Path.home() / ".cache" / "pihole-control-dev"
# Not in the cache: cleaning a cache must not allow work again.
RECORDS = pathlib.Path.home() / ".local" / "state" / "pihole-control-dev"
# The single file with which an earlier version of this script blocked work.
EARLIER_MARKER = STATE / "STOPPED-read-me.json"
PROJECT_NAME = "pihole-control"
LABEL = "pihole-control-dev=true"
GRADLE_CONTAINER = "pihole-control-dev-gradle"
WATCH_UNIT = "pihole-control-dev-watch.scope"
BLOCKED = 77
SECONDS_TO_END_BEFORE_KILLING = 10
NETWORK = "pihole-control-dev"
BUILD_IMAGE = os.environ.get("PIHOLE_DEV_BUILD_IMAGE", "pihole-control-android-build:local")
EMULATOR_IMAGE = os.environ.get("PIHOLE_DEV_EMULATOR_IMAGE", "pihole-control-android-emu:local")
PIHOLE_IMAGE = os.environ.get("PIHOLE_DEV_PIHOLE_IMAGE", "mpgirro/docker-pihole-unbound:2026.11.0")
# The Android version of the test phone. The emulator image holds the newest one; an older one is mounted.
ANDROID_API = os.environ.get("PIHOLE_DEV_ANDROID_API", "35")
IMAGE_ANDROID_API = "35"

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
    RECORDS.mkdir(parents=True, exist_ok=True)
    if command == "check":
        with only_workload("check"):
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
    elif command == "stops":
        waiting = watchdog_incidents.unacknowledged(RECORDS, EARLIER_MARKER)
        print("\n".join(watchdog_incidents.describe(RECORDS, each) for each in waiting) or "No stop is waiting.")
    elif command == "acknowledge" and len(arguments) == 1:
        watchdog_incidents.acknowledge(RECORDS, arguments[0])
        print("Acknowledged. The record stays.")
    else:
        sys.exit(__doc__)


# Workloads

def run_gradle(arguments):
    source = pathlib.Path(os.environ.get("PIHOLE_DEV_SOURCE", PROJECT))
    workspace, home, output = (STATE / name for name in ("workspace", "home", "output"))
    for directory in (workspace, home / "gradle", output):
        directory.mkdir(parents=True, exist_ok=True)
    with only_workload(" ".join(arguments)), stopping_on_signals():
        if own_containers():
            sys.exit("The lab is running. Remove it first: scripts/limited.py lab-down")
        require_room_for(MEMORY["gradle"])
        copy_project(source, workspace)
        (home / "gradle" / "gradle.properties").write_text(GRADLE_PROPERTIES)
        signing = [option for name in os.environ if name.startswith("RELEASE_KEY") for option in ("--env", name)]
        command = [
            "docker", "run", "--rm", "--name", GRADLE_CONTAINER, *limits("gradle", processors=4),
            "--user", f"{os.getuid()}:{os.getgid()}",
            "--env", "HOME=/home/dev", "--env", "GRADLE_USER_HOME=/home/dev/gradle", *signing,
            "--volume", f"{workspace}:/workspace", "--volume", f"{home}:/home/dev", "--volume", f"{output}:/output",
            "--workdir", "/workspace", "--entrypoint", "./gradlew", BUILD_IMAGE, "--console=plain", *arguments,
        ]
        return run_with_watchdog(command, " ".join(arguments))


def lab_up(with_emulator):
    phone = phone_options(ANDROID_API) if with_emulator else []
    with only_workload("lab-up"), stopping_on_signals(on_signal=stop_own_containers):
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
                *phone, "--entrypoint", "bash", EMULATOR_IMAGE, "/scripts/start-emulator.sh",
            )


def phone_options(api):
    """An Android version that the emulator image lacks comes from the official system image in STATE."""
    if api == IMAGE_ANDROID_API:
        return []
    images = STATE / "system-images" / f"android-{api}"
    if not (images / "default" / "x86_64" / "system.img").is_file():
        sys.exit(f"No system image for Android API {api} under {images}")
    return [
        "--env", f"ANDROID_API={api}", "--env", "ANDROID_TAG=default",
        "--volume", f"{images}:/opt/android-sdk/system-images/android-{api}:ro",
    ]


def run_watched_command(command):
    with only_workload(" ".join(command)), stopping_on_signals():
        limited = [
            "systemd-run", "--user", "--scope", "--quiet", "--collect", f"--unit={WATCH_UNIT}",
            "--property", f"MemoryMax={MEMORY['watch']}",
            "--property", "MemorySwapMax=0", "--property", "CPUQuota=100%",
            "--property", "CPUWeight=10", "--", *command,
        ]
        return run_with_watchdog(limited, " ".join(command), unit=WATCH_UNIT)


def limits(kind, processors):
    memory = str(MEMORY[kind])
    return [
        "--label", LABEL, "--label", f"{shared_lock.LABEL}={PROJECT_NAME}",
        "--memory", memory, "--memory-swap", memory, "--cpus", str(processors),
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
def only_workload(description):
    """Holds this project's lock and the shared one, after making sure that nothing stands in the way."""
    with open(STATE / "lock", "w") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            refuse(shared_lock.TAKEN, "another workload of this project is running. Only one may run at a time.")
        require_no_stop_waiting()
        with shared_lock.held(PROJECT_NAME, description, labelled_containers):
            require_no_leftovers()
            yield


def require_no_stop_waiting():
    waiting = watchdog_incidents.unacknowledged(RECORDS, EARLIER_MARKER)
    if waiting:
        details = "\n".join(watchdog_incidents.describe(RECORDS, each) for each in waiting)
        refuse(BLOCKED, f"the watchdog stopped earlier work, and only the owner allows more.\n{details}\n"
                        "Do not try again and do not start the work another way. Tell the owner.")


def require_no_leftovers():
    """A launcher that was killed outright leaves its work behind, which keeps running without a watchdog."""
    if unit_is_active(WATCH_UNIT):
        refuse(shared_lock.TAKEN, f"processes of an earlier run are still active: systemctl --user stop {WATCH_UNIT}")
    if GRADLE_CONTAINER in running_container_names():
        refuse(shared_lock.TAKEN, f"an earlier build is still running: docker stop {GRADLE_CONTAINER}")


def refuse(status, message):
    print(f"Cannot start: {message}", file=sys.stderr)
    raise SystemExit(status)


class Interrupted(BaseException):
    def __init__(self, number):
        super().__init__(number)
        self.number = number


@contextlib.contextmanager
def stopping_on_signals(on_signal=lambda: None):
    """Turns a request to end into an exception, so that the work is ended before the locks are given back."""

    signals = (signal.SIGINT, signal.SIGTERM, signal.SIGHUP)

    def interrupt(number, _frame):
        for each in signals:  # asking again must not cut the ending short
            signal.signal(each, signal.SIG_IGN)
        raise Interrupted(number)

    before = {each: signal.signal(each, interrupt) for each in signals}
    try:
        yield
    except Interrupted as interruption:
        on_signal()
        raise SystemExit(128 + interruption.number)
    finally:
        for each, handler in before.items():
            signal.signal(each, handler)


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


def run_with_watchdog(command, title, unit=None):
    services = other_services()
    finished = threading.Event()
    tripped = []
    # Its own process group, so that every process it starts can be ended with it.
    process = subprocess.Popen(command, start_new_session=True)

    def watch():
        reason = watch_host(services, finished, title)
        if reason:
            tripped.append(reason)
            end_workload(process, unit)

    watcher = threading.Thread(target=watch)
    watcher.start()
    try:
        exit_code = process.wait()
        finished.set()
        watcher.join()
        end_processes(process, unit)  # nothing may go on after the locks are given back
    except BaseException:  # also a signal that arrives during the lines above
        end_workload(process, unit)
        raise
    finally:
        finished.set()
        watcher.join()
    if tripped:
        print(f"STOPPED BY THE WATCHDOG: {tripped[0]}. See scripts/limited.py stops", file=sys.stderr)
        return BLOCKED
    return exit_code


def end_workload(process, unit):
    end_processes(process, unit)
    stop_own_containers()


def end_processes(process, unit):
    """Asks every process of the workload to end, and kills those that are still there after a while."""
    for number in (signal.SIGTERM, signal.SIGKILL):
        if not is_alive(process, unit):
            return
        with contextlib.suppress(ProcessLookupError, PermissionError):
            os.killpg(process.pid, number)
        if unit:
            subprocess.run(["systemctl", "--user", "kill", f"--signal={number.name}", unit], stderr=subprocess.DEVNULL)
        deadline = time.monotonic() + SECONDS_TO_END_BEFORE_KILLING
        while is_alive(process, unit) and time.monotonic() < deadline:
            time.sleep(0.1)


def is_alive(process, unit):
    process.poll()  # collects a child that has ended, which would otherwise still count
    try:
        os.killpg(process.pid, 0)
        return True
    except ProcessLookupError:
        return unit is not None and unit_is_active(unit)
    except PermissionError:
        return True


def unit_is_active(unit):
    return subprocess.run(["systemctl", "--user", "is-active", "--quiet", unit]).returncode == 0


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
                reason = immediate_problem(host) or problem_of(
                    services, lambda entry: print(json.dumps(entry), file=log, flush=True)
                )
            except Exception as error:  # a watchdog that cannot see must not let the workload go on
                sample, reason = {"error": repr(error)}, "the watchdog could not read the machine"
            previous = host
            samples.append(sample)
            print(json.dumps(sample), file=log, flush=True)
            reason = reason or lasting_problem(sample, counts)
            if reason:
                watchdog_incidents.record(RECORDS, reason, samples[-24:])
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
    """Containers of others that have been running for at least an hour. Short-lived ones come and go all the time.

    Which of them are disposable is decided here, once: nothing that changes during the run can hide a failure.
    """
    services = {
        identifier: {"name": name, "was_unhealthy": "(unhealthy)" in status, "lease": None}
        for identifier, (name, status) in running_containers().items()
        if re.match(r"Up (About an hour|\d+ (hours|days|weeks|months))", status)
    }
    for identifier, lease in disposable_containers(services).items():
        services[identifier]["lease"] = lease
    return services


def disposable_containers(services):
    """{identifier: lease} of those that are proven disposable. Only containers that declare it are looked into."""
    with contextlib.suppress(OSError, ValueError, subprocess.SubprocessError):
        label = f"label={disposable.LABEL_DISPOSABLE}=true"
        declaring = docker("ps", "--quiet", "--no-trunc", "--filter", label).split()
        declared = [each for each in declaring if each in services]
        if declared:
            lines = docker("inspect", "--format", disposable.INSPECT_FORMAT, *declared).splitlines()
            bridges = docker("network", "ls", "--filter", "driver=bridge", "--format", "{{.Name}}").split()
            covered = {
                facts["id"]: disposable.lease_covering(facts, bridges=bridges) for facts in map(json.loads, lines)
            }
            return {identifier: lease for identifier, lease in covered.items() if lease and identifier in services}
    return {}


def problem_of(services, note=lambda entry: None):
    running = running_containers()
    running_names = {name for name, _ in running.values()}
    for identifier, service in services.items():
        name, status = running.get(identifier, (service["name"], None))
        if status is None:
            if service.get("lease"):
                if not service.get("noted"):
                    note({"disposable_container_ended": name, "lease": service["lease"]})
                    service["noted"] = True
            # A new container under the same name is a deployment by someone else, not a failure.
            elif name not in running_names:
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

def labelled_containers():
    """(name, project) of every running container that takes part in the shared lock."""
    format_of_line = '{{.Names}}|{{.Label "%s"}}' % shared_lock.LABEL
    listing = docker("ps", "--filter", f"label={shared_lock.LABEL}", "--format", format_of_line)
    return [tuple(line.split("|", 1)) for line in listing.splitlines()]


def running_container_names():
    return docker("ps", "--format", "{{.Names}}").split()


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
