# Adoption plan: a shared lock for development work

**Status: plan only.** The shared lock is approved in principle and nothing here is installed. It is written for anybody who runs
several development workloads on one machine. Each project that takes part needs its own go-ahead. The reasons and the alternatives are in
the [proposal](shared-host-proposal.md).

## What it does

One lock for the whole user account of a development machine. Whoever wants to start a build, an emulator or a test
stack takes it first and keeps it until that work is gone. It is a file locked with `flock`, which
is part of Linux: the kernel gives the lock back when the holder ends, however it ends. There is no service and no scheduler.

**It protects only against workloads that take part.** Someone who runs `docker` or a build tool directly goes around it.
Each project therefore keeps its own limits and its own watchdog.

## The agreement

Small enough to be written into each project's own script. A shared library would tie the projects together for about 40 lines.

| | |
|---|---|
| Place | `$DEV_WORKLOAD_LOCK`, otherwise `${XDG_STATE_HOME:-~/.local/state}/dev-workloads/lock`. Outside every repository and every cache that gets cleaned. The folder has mode 700 and the file is never deleted: a new file with the same name would be a second lock |
| Taking it | `flock` exclusively, without waiting. If it is taken: try again every 5 s for up to `$DEV_WORKLOAD_WAIT` (default 0, so give up at once), then exit with status 75 ("try again later") |
| Holding it | The open file belongs to the script that supervises the work, not to the work. Child processes must not inherit it (close-on-exec), otherwise a Gradle daemon left behind would hold it for hours |
| Who has it | After taking it, the holder writes one line of JSON: project, short description, process id, start time. This is for people. It never decides who has the lock, because a killed holder leaves it behind |
| What is "substantial" | A build, a test suite, an emulator, a test stack of containers, an image build. Not: editing, `git`, formatting one file, a single request |
| One place, not a budget | One workload at a time. A budget of several would need book-keeping that `flock` does not do. The machine has never needed more |

### Containers that outlive their script

A lock ends with its process, containers do not. So containers of a workload carry the label `dev-workload=<project>`.

1. A script takes the lock.
2. It looks for *running* containers with that label. If there are any from another project, it gives the lock back and stops with status 75.
3. If they are its own and left over, it removes them as it does today.

A script never stops or removes anything of another project, also not when it looks abandoned. It names it, and a person decides.
Production containers do not have the label, so they are neither looked at nor counted.

### What it says when it cannot start

```
Cannot start: project-a is running "full verification" since 14:02 (process 41873).
Try again later, or wait for it with DEV_WORKLOAD_WAIT=1800.
```

```
Cannot start: containers of project-b are still running: project-b-test-db, project-b-test-app.
They belong to another project and were not touched. Ask there, or remove them yourself.
```

An agent that gets status 75 waits or stops. It does not start the work another way, and it does not remove the lock file.

## When something goes wrong

| Case | What happens |
|---|---|
| The holder crashes, is killed, or the terminal closes | The kernel releases the lock. Its containers are found by their label |
| The holder is killed and leaves processes that are not in a container | The lock is free although work goes on. So substantial work runs in a labelled container, or in a process group that the script ends before it exits; a script killed with `SIGKILL` cannot do the second |
| The machine restarts | The lock is free. Disposable containers have no restart policy, so they are gone or stopped |
| The holder hangs | The lock stays taken, which is right: the work is still there. The message names the process. Each project keeps its own maximum run time |
| The file or folder is missing | Created on first use |
| The file cannot be opened | Does not start, and says so. It never goes on without the lock |
| Text left by an earlier holder | Ignored unless the lock is really taken |
| Two projects start at the same moment | The kernel lets one through |
| Another user account, or a job inside a container | Not covered. Such a job needs the folder mounted, or is started by a script outside |

## Project by project

| | Project | To change | To find out first |
|---|---|---|---|
| 1 | Pi-hole Control: Gradle, emulator, two test Pi-holes, all through `scripts/limited.py` | The shared lock is taken next to its own; the label `dev-workload=pihole-control` next to `pihole-control-dev=true`. About 30 lines and tests | Nothing |
| 2 | A project with scripts of its own | The outermost script takes the lock; the label for disposable containers only | Which scripts start each other, so that they do not wait for themselves. Containers that serve users must never get the label |
| 3 | A project without such scripts | One wrapper around its build and tests | How it is built and tested, and whether its work needs limits of its own |

Which projects these are on a particular machine does not belong in a public repository. Keep that list with the machine.

A project without a script of its own can start with one line, without the message about the holder:
`flock -n -E 75 "$DEV_WORKLOAD_LOCK" <command>`. It also passes the lock on to child processes, so it only fits commands that leave nothing running.

A script that starts another participating script sets `DEV_WORKLOAD_HELD=<process id of the holder>`. The inner one then does not take the lock
again, after checking that this process is one of its own ancestors.

## Steps

| | Step | Needs | Done when |
|---|---|---|---|
| 1 | Pi-hole Control takes the shared lock as well as its own | A go-ahead for a small change of its own | Its tests cover: taken, free, killed holder, left-over text, containers of another project, a file that cannot be opened. A second copy of the script is refused with the right message |
| 2 | One other project | A go-ahead in that project | Starting both at once lets one through, in both directions, tried with harmless sleeping workloads |
| 3 | The others, one by one | A go-ahead each, after a look at how they build | The same test |
| 4 | One line in the instructions for agents of each project | With steps 1–3 | "Exit status 75 means wait or stop, never work around it" |
| 5 | After a month | – | A look at the watchdog logs: were there still overloads, and from work that does not take part? Only then is the system-wide ceiling of the proposal (step 2 there) worth its administrator rights |

Each step is useful for the projects that have done theirs, and can be undone by removing the lines.

## What stays as it is

- Limits for memory, processor time and processes, per workload. The lock says when, not how much.
- Each watchdog and its stopping conditions. Production monitoring is not touched and does not take part.
- Production containers, their configuration and their restart policies.
- No administrator rights, no system-wide configuration, no service.

## Decisions for the owner

| | Question | Options | Recommended | Consequence |
|---|---|---|---|---|
| 1 | May step 1 be done in Pi-hole Control as a separate small change? | Yes; or wait until another project is ready | Yes | Useful only once a second project takes part, but it is the reference for the others. Risk is low: without another participant nothing changes |
| 2 | Which project follows, and who changes it? | The one with the largest builds first; or all at once | The largest first, changed by whoever maintains it | Until then two projects can still overload the machine together |
| 3 | What happens when the lock is taken? | Give up at once; or wait up to 30 minutes | Give up at once, waiting only when asked for | Waiting hides the reason from whoever started the work, and several waiting jobs start one after another unattended |

None of them blocks other work.
