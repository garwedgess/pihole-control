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
| `scripts/limited.py lab-up [--emulator]` | Two disposable Pi-holes on a network with no route out, and an Android emulator if asked for |
| `scripts/limited.py watch -- <command>` | A command on the machine itself, such as a test script that uses the lab |
| `scripts/limited.py lab-down` | Removes the lab |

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

A lock allows one workload, and Gradle refuses to start while the lab is up. For people and agents this also means: no
second agent that builds or tests while another one does.

## When work may start and when it stops

It starts only if its full limit plus 6 GiB of memory is available (12 GiB for Gradle), 30 GiB of disk is free and the
load is below 30. If not, wait. Do not lower the limits and do not stop other services to make room.

While it runs, the machine is read every 5 seconds. The workload is stopped when

- less than 5 GiB of memory is available, or less than 20 GiB of disk is free;
- for 30 seconds the load is above 60, or the sixteen other threads are more than 85 % busy, or more than 2000 pages
  per second are swapped;
- a container of another project that had been running for an hour or longer restarts, becomes unhealthy or disappears;
- the machine cannot be read.

Only containers labelled `pihole-control-dev=true` are stopped. The reason and the last two minutes of readings go to
`~/.cache/pihole-control-dev/STOPPED-read-me.json`, and nothing starts again until someone has read and deleted it.
All readings are in `watchdog.jsonl` in the same directory.

## What this does not protect against

- Disk speed is not limited. The host has no per-container setting for it that needs no change to the system.
- The lab is watched only during `watch` and has only its hard limits in between. Do not leave it running.
- Other projects on the same machine can start work of their own. The watchdog reacts to the machine as a whole, so it
  then stops this project's work, also when this project is not the cause. A [shared lock](shared-host-proposal.md) is approved in principle, and there is a [plan](shared-lock-adoption-plan.md).
- Someone can still run `docker` or `./gradlew` directly. The rule in [AGENTS.md](../../AGENTS.md) forbids it on a
  shared machine; nothing enforces it.

`python3 scripts/limited_test.py` tests the decisions of the watchdog.
