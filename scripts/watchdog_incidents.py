"""Records of watchdog stops. Each stop blocks further work until the owner acknowledges it.

A record is written once and never changed or removed by these scripts. The acknowledgement is a separate file.
This stops mistakes and ordinary automation. It cannot stop somebody, or an agent, that may write anywhere the owner
may: see docs/development/resource-limits.md.
"""
import datetime
import getpass
import hashlib
import json
import os
import pathlib
import secrets
import stat
import sys

# Only root can create this folder. When it exists, only acknowledgements in it count.
OWNER_ACKNOWLEDGEMENTS = pathlib.Path("/etc/pihole-control-dev/acknowledged")


def record(state, reason, samples):
    """Stores a new stop and returns its identifier."""
    identifier = f"{datetime.datetime.now():%Y%m%dT%H%M%S}-{secrets.token_hex(3)}"
    _store(state, identifier, json.dumps({"reason": reason, "last_samples": samples}, indent=2) + "\n")
    return identifier


def unacknowledged(state, earlier_marker=None):
    """The stops that still block work, oldest first. Anything that cannot be read counts as blocking."""
    if earlier_marker and earlier_marker.exists():
        _adopt(state, earlier_marker)
    return sorted(
        identifier for identifier, digest in _known(state).items() if not _is_acknowledged(state, identifier, digest)
    )


def describe(state, identifier):
    path = _record_path(state, identifier)
    digest = _known(state).get(identifier)
    if not path.exists():
        return f"{identifier}: its record is missing"
    text = path.read_text(errors="replace")
    changed = " (the record was changed after the stop)" if _digest(text) != digest else ""
    try:
        content = json.loads(text)
        last = content["last_samples"][-1] if content["last_samples"] else {}
        return f"{identifier}: {content['reason']}{changed}\n  last reading: {json.dumps(last)}\n  record: {path}"
    except (ValueError, KeyError, TypeError):
        return f"{identifier}: unreadable record{changed}: {path}"


def acknowledge(state, identifier, ask=input, is_terminal=None):
    """For the owner, at a terminal. Raises SystemExit and stores nothing unless everything is right."""
    if identifier not in unacknowledged(state):
        sys.exit(f"No stop with the identifier {identifier!r} is waiting for an acknowledgement.")
    if OWNER_ACKNOWLEDGEMENTS.exists():
        sys.exit(f"On this machine only root acknowledges: sudo touch {OWNER_ACKNOWLEDGEMENTS / identifier}")
    if not (is_terminal() if is_terminal else sys.stdin.isatty() and sys.stdout.isatty()):
        sys.exit("Only the owner acknowledges a stop, by typing at a terminal.")
    print(describe(state, identifier))
    if ask("Type the identifier to allow work again: ").strip() != identifier:
        sys.exit("Not acknowledged: that is not the identifier.")
    directory = state / "acknowledgements"
    directory.mkdir(parents=True, exist_ok=True)
    entry = {
        "incident": identifier,
        "sha256": _known(state)[identifier],
        "time": datetime.datetime.now().isoformat(timespec="seconds"),
        "user": getpass.getuser(),
    }
    _write_once(directory / f"{identifier}.json", json.dumps(entry, indent=2) + "\n")


def _store(state, identifier, text):
    directory = state / "incidents"
    directory.mkdir(parents=True, exist_ok=True)
    _write_once(_record_path(state, identifier), text)
    with open(state / "incidents.jsonl", "a") as ledger:
        print(json.dumps({"incident": identifier, "sha256": _digest(text)}), file=ledger, flush=True)
        os.fsync(ledger.fileno())


def _write_once(path, text):
    with open(path, "x") as file:
        file.write(text)
        file.flush()
        os.fsync(file.fileno())
    path.chmod(stat.S_IRUSR)


def _known(state):
    """Identifier and digest of every stop, from the ledger and from the records, so losing one of them is noticed."""
    known = {}
    for path in (state / "incidents").glob("*.json"):
        known[path.stem] = _digest(path.read_text(errors="replace"))
    ledger = state / "incidents.jsonl"
    if ledger.exists():
        for number, line in enumerate(ledger.read_text(errors="replace").splitlines(), start=1):
            try:
                entry = json.loads(line)
                known[entry["incident"]] = entry["sha256"]
            except (ValueError, KeyError, TypeError):
                known[f"damaged-ledger-line-{number}"] = _digest(line)
    return known


def _is_acknowledged(state, identifier, digest):
    if OWNER_ACKNOWLEDGEMENTS.exists():
        information = OWNER_ACKNOWLEDGEMENTS.stat()
        writable_by_others = information.st_mode & (stat.S_IWGRP | stat.S_IWOTH)
        return information.st_uid == 0 and not writable_by_others and (OWNER_ACKNOWLEDGEMENTS / identifier).exists()
    try:
        entry = json.loads((state / "acknowledgements" / f"{identifier}.json").read_text())
        return entry["incident"] == identifier and entry["sha256"] == digest
    except (OSError, ValueError, KeyError, TypeError):
        return False


def _record_path(state, identifier):
    return state / "incidents" / f"{identifier}.json"


def _adopt(state, marker):
    """An earlier limited.py wrote a single file. Its stop is taken over and the file stays where it is."""
    text = marker.read_text(errors="replace")
    identifier = f"earlier-{_digest(text)[:12]}"
    if identifier not in _known(state):
        _store(state, identifier, text)


def _digest(text):
    return hashlib.sha256(text.encode()).hexdigest()
