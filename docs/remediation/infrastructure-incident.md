# Infrastructure incident, 23 December 2026

Development work for this project overloaded the machine it runs on, and services that have nothing to do with it
restarted. This repository is public, so services are counted and not named here. The owner has a complete version.
Times are local (GMT). Load is the one-minute average on a machine with 20 threads.

## Confirmed

| Time | Fact |
|---|---|
| 12:36 | Three containers were started for Batch B: a build (8 threads, 10 GB), a second build for a review agent (6 threads, 9 GB) and an Android emulator with **no limit at all** |
| 12:47–12:57 | A release build, the agent's own builds and emulator tests, and another compilation ran at the same time |
| 13:06–13:10 | 13 containers of other services restarted |
| 13:09:43 | Load **354** (five minutes: 259). The emulator used 8.2 processors, the agent's build 2.6 |
| 13:10:02 | 8.9 GB of memory was available, just after one build process had been stopped. Swap was full (941 of 975 MB) |
| 13:10:27 | All three were limited to 4 threads and 5 to 7 GB |
| 13:15:35 | Load 2.6. The 13 containers ran again; 12 reported healthy, one has no health check |
| 13:22 | The next release build was started, with the emulator still running |
| 13:29–13:40 | **A second wave: 19 containers restarted**, seven of them for the second time |
| 13:37, 13:38 | The emulator and the build container ended by themselves, with codes 139 and 137, not marked as out of memory |
| 13:46 | Load 3.2, but the 15-minute average was still 198 |

At least 25 containers restarted in total. The second wave was found only on review, from the uptimes Docker reports,
and **was not reported with Batch B**. The statement made then that later load did not come from these builds had no basis. Neither had the statement that the builds "used up the memory": what was measured is extreme load.

## Likely, not proven

- The first wave was caused by this work. The load, the processes behind it and the restarts coincide.
- The second wave was too. A release build and the emulator were running, although within limits. What ended them
  and what else ran at that time is not known.
- The restarts were made by the container manager and the service that restarts unhealthy containers, because health
  checks timed out. Their logs were not read.

## Not known

- Whether any service lost data or requests while it restarted. A passing health check does not show that.
- The exact restart times of the second wave. They are derived from rounded uptimes and are accurate to a minute or two.
- Whether containers of the second wave also restarted in the first.

## Another project's observation period

Another project on the same machine was in an observation period. One of its containers restarted at 13:09. Its
records between about 12:47 and 13:46 may have gaps or show delays that were caused here. Its database and records
were not read or changed. Containers of that project were created again at 15:31 and 15:51 with new images. That
looks like a deployment; who or what did it was not looked into. There is no evidence that it is related.

## Recovery

Nobody repaired anything by hand. The services came back by themselves once the load was gone. At 16:37 and again at
17:16 no container on the machine reported unhealthy.

## What was wrong

1. The emulator had no limits, and the limits of the builds added up to 14 of 20 threads and 19 GB of 32.
2. An agent and the main session built and tested at the same time.
3. Nothing watched the machine, so it was noticed by chance.
4. After the first wave, work went on under tighter limits without checking what had happened.

## What changed

All work goes through one script with hard limits, one workload at a time, room to start, and a watchdog that stops it:
[resource limits](../development/resource-limits.md). The rules are permanent in [AGENTS.md](../../AGENTS.md). All of it
together, the emulator included, can use at most 4 threads and 6.5 GiB.
