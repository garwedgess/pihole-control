"""Tells temporary containers of development work from services, for the watchdog of limited.py.

A container is a service unless it is proven disposable: it declares itself with two labels, a lease that belongs to
a living process of this account lists its full identifier, and nothing about it is built to stay. Names, images and
age prove nothing. The only thing that changes for a disposable container is that its disappearance stops no work.

A test launcher that wants this takes a lease, starts its containers with the labels, adds their identifiers and ends
the lease after removing them:

    lease=$(python3 disposable.py take 3600 $$)
    id=$(docker run --detach --label dev-workload.disposable=true --label dev-workload.lease=$lease ...)
    python3 disposable.py add $lease $id
    ...
    docker rm --force $id; python3 disposable.py end $lease

This guards against mistakes, not against intent: whoever runs as the owner can write a lease.
"""
import json
import os
import pathlib
import re
import secrets
import stat
import sys
import time

import shared_lock

LABEL_DISPOSABLE = "dev-workload.disposable"
LABEL_LEASE = "dev-workload.lease"
MAXIMUM_SECONDS = 24 * 60 * 60
LOOPBACK = ("127.0.0.1", "::1")
# What `docker inspect` is asked for. Nothing else is read: the environment of a container may hold secrets.
INSPECT_FORMAT = (
    '{"id":{{json .Id}},"labels":{{json .Config.Labels}},"restart_policy":{{json .HostConfig.RestartPolicy.Name}},'
    '"publish_all":{{json .HostConfig.PublishAllPorts}},"port_bindings":{{json .HostConfig.PortBindings}},'
    '"network_mode":{{json .HostConfig.NetworkMode}},"mounts":{{json .Mounts}},'
    '"networks":[{{range $name, $_ := .NetworkSettings.Networks}}"{{$name}}",{{end}}""]}'
)


def lease_folder():
    return shared_lock.lock_path().parent / "leases"


def take(seconds, process, folder=None):
    """A new lease for the process with this number. Returns its identifier."""
    if not 0 < seconds <= MAXIMUM_SECONDS:
        raise ValueError(f"A lease lasts at most {MAXIMUM_SECONDS} seconds.")
    if process <= 1 or os.stat(f"/proc/{int(process)}").st_uid != os.getuid():
        raise ValueError("A lease is for a process of this account.")
    folder = folder or lease_folder()
    folder.mkdir(mode=0o700, parents=True, exist_ok=True)
    identifier = secrets.token_hex(8)
    lease = {"expires": time.time() + seconds, "process": process, "started": started_at(process), "containers": []}
    _write(folder / f"{identifier}.json", lease)
    return identifier


def add(identifier, containers, folder=None):
    if not all(re.fullmatch("[0-9a-f]{64}", each) for each in containers):
        raise ValueError("A lease lists full container identifiers.")
    path = (folder or lease_folder()) / f"{_checked(identifier)}.json"
    lease = json.loads(path.read_text())
    lease["containers"] = sorted({*lease["containers"], *containers})
    _write(path, lease)


def end(identifier, folder=None):
    ((folder or lease_folder()) / f"{_checked(identifier)}.json").unlink(missing_ok=True)


def lease_covering(facts, folder=None, bridges=("bridge",)):
    """The lease that proves this container disposable, or None. Whatever cannot be read or checked gives None."""
    try:
        labels = facts["labels"]
        if labels[LABEL_DISPOSABLE] != "true" or _built_to_stay(facts, bridges):
            return None
        folder = folder or lease_folder()
        identifier = _checked(labels[LABEL_LEASE])
        path = folder / f"{identifier}.json"
        if not (_private(folder, stat.S_ISDIR) and _private(path, stat.S_ISREG)):
            return None
        lease = json.loads(path.read_text())
        is_current = time.time() < lease["expires"] and started_at(lease["process"]) == lease["started"]
        return identifier if is_current and facts["id"] in lease["containers"] else None
    except (OSError, ValueError, KeyError, TypeError, AttributeError):
        return None


def started_at(process):
    """When the process started, which tells it from a later one with the same number."""
    text = pathlib.Path(f"/proc/{int(process)}/stat").read_text()
    fields = text.rsplit(")", 1)[1].split()  # the name before may hold spaces and brackets
    if fields[0] in ("Z", "X"):
        raise ProcessLookupError(process)
    return int(fields[19])


def _built_to_stay(facts, bridges):
    """Restarts by itself, can be reached from outside this machine, or keeps what it writes."""
    published = (binding for bindings in (facts["port_bindings"] or {}).values() for binding in bindings or ())
    keeps_data = any(
        (mount["Type"] == "volume" and not re.fullmatch("[0-9a-f]{64}", mount["Name"]))
        or (mount["Type"] == "bind" and mount["RW"])
        for mount in facts["mounts"]
    )
    # Only networks of Docker's own bridge: not the host's, another container's or one on the local network.
    mode = facts["network_mode"]
    reachable = mode != "none" and any(name not in bridges for name in [*filter(None, facts["networks"]), mode]
                                       if name != "default")
    return (
        facts["restart_policy"] not in ("", "no")
        or facts["publish_all"]
        or reachable
        or any(binding["HostIp"] not in LOOPBACK for binding in published)
        or keeps_data
    )


def _private(path, is_kind):
    information = path.lstat()  # a link is neither a folder nor a regular file
    writable_by_others = information.st_mode & (stat.S_IWGRP | stat.S_IWOTH)
    return is_kind(information.st_mode) and information.st_uid == os.getuid() and not writable_by_others


def _checked(identifier):
    if not re.fullmatch("[0-9a-f]{16}", identifier):
        raise ValueError("Not a lease identifier.")
    return identifier


def _write(path, lease):
    temporary = path.with_suffix(".new")
    descriptor = os.open(temporary, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(descriptor, "w") as file:
        json.dump(lease, file)
    temporary.replace(path)


def main(arguments):
    if len(arguments) == 3 and arguments[0] == "take":
        print(take(int(arguments[1]), int(arguments[2])))
    elif len(arguments) >= 3 and arguments[0] == "add":
        add(arguments[1], arguments[2:])
    elif len(arguments) == 2 and arguments[0] == "end":
        end(arguments[1])
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main(sys.argv[1:])
