# Proposal: tell disposable development containers from services

Status: **approved by the owner and implemented** on 26 December 2026 in `scripts/disposable.py`, with the lease alone
(no root-owned approval). Host network is also treated as service-like. It helps only containers of a project whose
launcher takes leases; no other project was changed. The rule as built: [resource limits](../development/resource-limits.md).

## Problem

The watchdog treats every container of another project that had run for an hour or longer as a service. When one
disappears, the work stops and waits for the owner ([resource limits](../development/resource-limits.md)). A temporary
container of somebody's test run that lives longer than an hour is counted too. Its normal end then looks like a
failure. This happened on 25 December 2026. The record of the stop does not show who removed that container or why.

## Rule

A container is a service unless it is proven disposable. Names, images and age prove nothing.

It is disposable only when **all** of these hold when the watchdog first sees it:

| | Condition | Why |
|---|---|---|
| Declared | It has the label `dev-workload.disposable=true` and a label `dev-workload.lease=<identifier>` | Its creator says so |
| Owned | A lease file with that identifier, in the folder of the shared development lock, lists its **full container ID**. The file and folder belong to the owner's account and nobody else can write them. The lease has not expired, and the process that took it (process ID and start time) was alive when the container was first seen | A label alone can be copied into a service definition. An ID cannot be written down before the container exists |
| Not service-like | No restart policy, no port published beyond the loopback address, no named volume | A container that is meant to survive is monitored, whatever it declares |

If anything is missing, unreadable or contradictory, it is a service.

## What changes for a disposable container

Only one thing: its **disappearance** does not stop work. It is written to the watchdog log with the lease that covered
it. Everything else stays:

- a disposable container that restarts or becomes unhealthy stops work as before;
- memory, load, swap and disk limits apply as before;
- services are monitored exactly as before.

The decision is taken when the watchdog starts and does not change during the run, so a label or lease added later
cannot hide a failure that is in progress.

## Who writes the lease

A small helper beside the shared lock, used by a project's test launcher: take a lease, start the containers, add their
IDs, and end the lease when they are removed. A project that does not use it keeps today's behaviour. Each project
adopts it as a task of its own.

## Limits of the protection

A process that runs as the owner and may use Docker can forge a lease, as it can already forge an acknowledgement. This
guards against mistakes, not against intent. A stronger form needs the owner to approve each project once in a
root-owned file under `/etc`, as acknowledgements can be.

## Alternatives not proposed

| Alternative | Why not |
|---|---|
| Ignore names matching a pattern | Anything can be named so |
| Raise the hour | Only moves the problem, and weakens monitoring of services |
| A list of services to watch | A service that was forgotten is not watched. The default must be to watch |
| Trust the label alone | Copied compose files carry labels with them |

## Tests it would need

Each condition missing on its own gives a service. A forged label without a lease, a lease for another ID, an expired
lease, a writable lease folder and a restart policy give a service. A proven disposable container may disappear; the
same container restarting or turning unhealthy still stops work; a service disappearing still stops work.

## Decision for the owner

Whether to implement it, and whether the lease alone is enough or approval in a root-owned file is wanted.
