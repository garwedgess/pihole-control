# Resource limits for development

This project is built and tested on a machine that also runs services that people depend on. On 23 December 2026 development
work overloaded it and a number of those services restarted ([incident](../remediation/infrastructure-incident.md)).
Since then every build, test, emulator and test Pi-hole is started through `scripts/limited.py`. Nothing on the machine
itself was reconfigured: the limits belong to the containers this script starts.

## Use

| Command | Runs |
|---|---|
| `scripts/limited.py check` | Nothing. Says whether there is room for a build |
| `scripts/limited.py gradle <arguments>` | One Gradle build on a copy of the working tree. Results are in `~/.cache/pihole-control-dev/workspace` |
| `scripts/limited.py lab-up [--emulator]` | Two disposable Pi-holes on a network with no route out, and an Android emulator if asked for. `PIHOLE_DEV_ANDROID_API=24` gives Android 7, from the official system image unpacked under the cache directory in `system-images/android-24/default/` |
| `scripts/limited.py watch -- <command>` | A command on the machine itself, such as a test script that uses the lab |
| `scripts/limited.py lab-down` | Removes the lab |
| `scripts/limited.py stops` | Nothing. Lists the watchdog stops that wait for the owner |
| `scripts/limited.py acknowledge <identifier>` | For the owner only, see [after a stop](#after-a-stop) |

Exit status 75 means that something else is running: try later. 77 means that a watchdog stop waits for the owner: do
not try again.

The build and emulator images are not published. Name your own with `PIHOLE_DEV_BUILD_IMAGE` (JDK 21 and the Android
SDK) and `PIHOLE_DEV_EMULATOR_IMAGE`.

## Limits

The machine has 20 processor threads (12 on six performance cores, 8 on efficiency cores), 32 GB of
memory and 1 GB of swap that is nearly always full. Its other services normally need 13 to 17 GB.

| | Gradle | Emulator | Each Pi-hole | `watch` command |
|---|---|---|---|---|
| Memory, no swap on top | 6 GiB | 5 GiB | 256 MiB | 1 GiB |
| Processor time | 4 threads | 4 threads | 1 thread | 1 thread |
| Allowed threads | 16–19 | 16–19 | 16–19 | any |
| Priority for processor time | 64 (normal is 1024) | 64 | 64 | 10 (normal is 100) |
| Processes and threads | 3000 | 3000 | 3000 | |

Everything in containers shares the same four threads, so all of it together can never use more than a fifth of the
processor. If the machine does run out of memory, the kernel ends these containers first (`oom-score-adj` 1000).
They never restart by themselves.

Inside those limits: Gradle heap 2 GB and metaspace 768 MB, Kotlin daemon heap 1.5 GB, two workers, no parallel
projects, one test process at a time (the default), emulator with 3 processors and 2 GB of memory.

## One at a time

A lock allows one workload of this project, and Gradle refuses to start while the lab is up. A second lock, shared by
the whole user account, allows one workload across all projects that take part: it is `$DEV_WORKLOAD_LOCK`, or
`~/.local/state/dev-workloads/lock`. A workload does not start while the lock is taken or while containers labelled
`dev-workload` of another project run. It gives up at once; `DEV_WORKLOAD_WAIT=<seconds>` makes it wait. Projects that
do not take part are not held back. Today only this one does ([plan](shared-lock-adoption-plan.md)).

The script keeps the locks until the work is gone. On Ctrl-C, `SIGTERM` or a closed terminal it first ends its
processes and containers. A script that is killed with `SIGKILL` cannot do that: the kernel frees the locks, the work
goes on without a watchdog, and the next start is refused until it has been ended.

For people and agents one at a time also means: no second agent that builds or tests while another one does.

## When work may start and when it stops

It starts only if its full limit plus 6 GiB of memory is available (12 GiB for Gradle), 30 GiB of disk is free and the
load is below 30. If not, wait. Do not lower the limits and do not stop other services to make room.

While it runs, the machine is read every 5 seconds. The workload is stopped when

- less than 5 GiB of memory is available, or less than 20 GiB of disk is free;
- for 30 seconds the load is above 60, or the sixteen other threads are more than 85 % busy, or more than 2000 pages
  per second are swapped;
- a container of another project that had been running for an hour or longer restarts, becomes unhealthy or disappears;
- the machine cannot be read.

A temporary container of development work can be told apart from a service ([disposable containers](#disposable-containers)).

Only the processes of the stopped workload and containers labelled `pihole-control-dev=true` are stopped. All readings
are in `~/.cache/pihole-control-dev/watchdog.jsonl`.

## Disposable containers

Every container of another project is a service unless all of this holds when the watchdog starts:

| | Condition |
|---|---|
| Declared | Labels `dev-workload.disposable=true` and `dev-workload.lease=<identifier>` |
| Registered | A lease of that identifier lists its full container ID. The lease lies beside the shared lock, belongs to the account, nobody else can write it, it has not expired (a day at most) and the process that took it is alive |
| Not built to stay | No restart policy, no port published beyond loopback, only Docker bridge networks, no named volume and no writable folder of the machine |

The one difference: it may **disappear** without stopping work, which is written to `watchdog.jsonl`. Restarting or
turning unhealthy still stops work, and all limits on the machine apply unchanged. A launcher uses it with
`scripts/disposable.py`, whose top comment shows how. A project that does not is watched as before. A lease guards
against mistakes, not intent: whoever runs as the owner can write one.

## After a stop

The reason and the last two minutes of readings are stored in `~/.local/state/pihole-control-dev/incidents`, one
read-only file for each stop, and listed in `incidents.jsonl` beside it. From then on nothing starts (status 77), also
when the machine has recovered. Whoever ran the work, a person or an agent, reports the stop and waits.

The owner reads the record and, to allow work again, types in a terminal:

    scripts/limited.py stops
    scripts/limited.py acknowledge <identifier>

The acknowledgement is a file of its own. The record stays. Each stop needs its own.

This stops mistakes and ordinary automation. **It does not stop somebody who sets out to get around it:** a process of
the same user can write the files itself, and can pretend to be a terminal. For a boundary that it cannot cross, the
owner creates a folder that only root may write, once, on the machine:

    sudo install -d -m 755 /etc/pihole-control-dev/acknowledged

From then on only files in that folder count (`sudo touch /etc/pihole-control-dev/acknowledged/<identifier>`), provided
the account of the agent cannot use `sudo` without a password and is not in the `docker` group, which amounts to the same.
It is not set up by these scripts.

## What this does not protect against

- Disk speed is not limited. The host has no per-container setting for it that needs no change to the system.
- The lab is watched only during `watch` and has only its hard limits in between. Do not leave it running.
- Other projects on the same machine can start work of their own. The watchdog reacts to the machine as a whole, so it
  then stops this project's work, also when this project is not the cause.
- Someone can still run `docker` or `./gradlew` directly. The rule in [AGENTS.md](../../AGENTS.md) forbids it on a
  shared machine; nothing enforces it.

`python3 scripts/limited_test.py` tests the limits. `python3 scripts/guards_test.py` tests the stops, the
acknowledgement, the locks and the ending of processes, without containers and without loading the machine.
`python3 scripts/disposable_test.py` tests what counts as disposable.
