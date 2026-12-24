# Proposal: one development budget for all projects on a machine

**Status: this is the proposal as it was made.** Step 1 is now in this project, at another place than proposed here; the
[adoption plan](shared-lock-adoption-plan.md) and [resource limits](resource-limits.md) say how it works. The rest is not installed
and needs the owner's decision, because it concerns other projects.

## Problem

`scripts/limited.py` limits this project. Its lock is this project's own, so two projects can each start a build that is
reasonable alone and too much together. During Batch D test containers or a build of another project were running
at least twice when this project had work to do. The lock knew nothing about them.
The watchdog sees such a situation only after it has begun, and then stops this project, whoever caused it.

## Step 1, recommended: a shared lock

No administrator rights, no service, about 20 lines per project.

| | |
|---|---|
| Place | `~/.cache/dev-workloads/lock`, outside every repository |
| Rule | Every wrapper script takes this lock (`flock`) before a build, an emulator or a test stack, and holds it until the work is gone |
| Waiting | Wait with a time limit, then give up with the name of the holder. Never start anyway |
| Who holds it | The holder writes project, command and start time into the file. The kernel frees the lock when the process ends, so it cannot stay behind |
| Containers that outlive the script | They carry a common label, `dev-workload=<project>`. A script that gets the lock also refuses to start while such a container of another project runs |
| Limits | Each project keeps its own limits and watchdog |

In this project it would be a second lock in `limited.py`. The other projects have to adopt it as well; until they do, it protects nothing.

**Weakness:** it is an agreement. Someone who runs `docker` directly goes around it.

## Step 2, optional: a hard ceiling by the system

Needs administrator rights and a change to the machine, so only with explicit approval.

A systemd slice, for example `dev-workloads.slice` with `CPUQuota=800%`, `CPUWeight=20`, `MemoryMax=14G` and `MemorySwapMax=0`, in which
all development containers run (`docker run --cgroup-parent=dev-workloads.slice`). The kernel then enforces the sum, whatever the
projects do. It could also limit disk speed, which nothing limits now. It requires the systemd cgroup driver and does not catch containers
started without the option.

## Not recommended

| Idea | Why not |
|---|---|
| A central scheduler or queue service | One more service to run and repair, for a handful of builds a day |
| Limits for all containers in the Docker configuration | Would change production services |
| A second machine or hosted CI for all heavy work | The best isolation, but a cost and a decision of its own. Hosted CI can take over builds once the branch may be pushed |

## Decision needed

1. May the other projects' scripts be changed to take the shared lock?
2. Is the slice wanted, and who installs it?
