"""One lock for all development work of a user account, shared by the projects that take part.

The agreement is in docs/development/shared-lock-adoption-plan.md. The lock is an advisory `flock`: the kernel gives it
back when its holder ends, however it ends. Containers live longer than their scripts, so they carry a label, and a
running container of another project also means "taken". Work that does not take part is not seen.
"""
import contextlib
import datetime
import fcntl
import json
import os
import pathlib
import sys
import time

LABEL = "dev-workload"
TAKEN = 75  # "try again later"
SECONDS_BETWEEN_TRIES = 5


def lock_path():
    configured = os.environ.get("DEV_WORKLOAD_LOCK")
    if configured:
        return pathlib.Path(configured)
    state = os.environ.get("XDG_STATE_HOME") or pathlib.Path.home() / ".local" / "state"
    return pathlib.Path(state) / "dev-workloads" / "lock"


@contextlib.contextmanager
def held(project, description, running_containers, path=None, wait_seconds=None):
    """Holds the lock while the block runs, or ends the program with status 75.

    `running_containers` returns (name, project) for every running container that has the label.
    """
    path = path or lock_path()
    wait_seconds = float(os.environ.get("DEV_WORKLOAD_WAIT", 0)) if wait_seconds is None else wait_seconds
    try:
        path.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
        # Not inherited by child processes, so one that is left behind does not keep the lock.
        descriptor = os.open(path, os.O_RDWR | os.O_CREAT | os.O_CLOEXEC, 0o600)
    except OSError as error:
        _refuse(f"the shared lock {path} cannot be opened ({error.strerror}). Nothing starts without it.")
    try:
        deadline = time.monotonic() + wait_seconds
        while not _try_to_lock(descriptor):
            if time.monotonic() >= deadline:
                _refuse(_holder_message(path))
            time.sleep(min(SECONDS_BETWEEN_TRIES, max(0.0, deadline - time.monotonic())))
        foreign = sorted(f"{name} ({owner})" for name, owner in running_containers() if owner != project)
        if foreign:
            _refuse(
                f"containers of another project are still running: {', '.join(foreign)}. "
                "They were not touched. Ask there, or remove them yourself."
            )
        holder = {
            "project": project, "work": description, "process": os.getpid(),
            "since": datetime.datetime.now().isoformat(timespec="seconds"),
        }
        os.ftruncate(descriptor, 0)
        os.pwrite(descriptor, (json.dumps(holder) + "\n").encode(), 0)
        yield
    finally:
        os.close(descriptor)


def _try_to_lock(descriptor):
    try:
        fcntl.flock(descriptor, fcntl.LOCK_EX | fcntl.LOCK_NB)
        return True
    except BlockingIOError:
        return False


def _holder_message(path):
    """The text is for people. A killed holder leaves it behind, so it never decides who has the lock."""
    try:
        holder = json.loads(path.read_text())
        return (
            f"{holder['project']} is running \"{holder['work']}\" since {holder['since']} "
            f"(process {holder['process']}). Try again later, or wait for it with DEV_WORKLOAD_WAIT=1800."
        )
    except (OSError, ValueError, KeyError, TypeError):
        return "another development workload holds the shared lock. Try again later."


def _refuse(message):
    print(f"Cannot start: {message}", file=sys.stderr)
    raise SystemExit(TAKEN)
