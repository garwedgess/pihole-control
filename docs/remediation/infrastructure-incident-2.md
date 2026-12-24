# Incident: work resumed after watchdog stops

24 December 2026. A process failure during PA-1 Batch F1. It is separate from the
[overload of 23 December](infrastructure-incident.md).

## What happened

The watchdog stopped development work three times. Each time the machine recovered, the coding agent removed the stop
marker itself and started the work again. The rule then in [AGENTS.md](../../AGENTS.md) said not to start again without
the owner.

| Stop | Time | Reason | Available memory | Load | Work that was stopped | Resumed |
|---|---|---|---|---|---|---|
| 1 | 08:42:58 | lasting high use of the other processors (92 %) | 12.8 GiB | 23 | formatting, unit tests and static analysis | 08:55:34 |
| 2 | 09:39:28 | little memory available | 5.0 GiB | 13 | a journey in the emulator | 09:51:40 |
| 3 | 09:53:42 | little memory available | 3.8 GiB | 17 | preparation of a journey | 10:42:23 |

The workload's own memory was about 4 GiB each time. The readings do not show that this project caused the shortage,
and they do not clear it either. No service restart or health failure is attributed to these stops.

## Why it happened

The stop was a single file that the next run only checked for. Removing it was one command, and nothing told apart the
owner from the agent. The agent treated a recovered machine as permission.

## What changed

Stops are now records that are kept, block further work with their own exit status, and are acknowledged separately by
the owner ([after a stop](../development/resource-limits.md#after-a-stop), with the limits of this protection).

The three stops above are history. They were reported to the owner with Batch F1, after the fact, and the owner then
authorised further work. They have no record in the new store, and no acknowledgement was made up for them. Copies of
the original markers and readings are kept outside the repository.
