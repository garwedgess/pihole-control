# Working in this repository

Android app that controls Pi-hole 6 servers. Kotlin, Compose, Hilt, Ktor and SQLDelight in one `app` module.
Work in progress and its history: [docs/remediation/status.md](docs/remediation/status.md).

## Shared machine

The development machine also runs services that people depend on. These rules are permanent.

- Start every build, test, emulator and test server through `scripts/limited.py`, never with `docker` or `./gradlew`
  directly. Limits, start and stop conditions: [docs/development/resource-limits.md](docs/development/resource-limits.md).
- One substantial workload at a time. No parallel builds, emulators, test suites or agents that run them.
- If there is no room, wait. Never raise the limits, stop other services or change their health checks to make room.
- If the watchdog stops a workload (status 77), stop, tell the owner why, and wait. This comes before finishing any
  task, also when the machine has recovered. Only the owner acknowledges a stop: never run
  `limited.py acknowledge`, never write or remove its records, and never start the work another way.
- Only touch containers, networks and files that this project created. No broad cleanup such as `docker system prune`.
- Do not inspect or change other services, their data or their configuration. Reading the load, memory and container
  health of the machine is fine.
- Never connect to a real Pi-hole. Use the disposable ones of the lab.

## Changes

- Never read, list or search the owner's signing keys. Make a throwaway key to test a signed build.
- Do not push, merge, publish or release unless the owner asks for it.
- `docs/audit/` is a fixed baseline. Never edit it.
- Keep addresses, passwords and names of real servers out of code, logs, tests and documents. The repository is public.
- Commits are small. Their messages have no co-author or tool attribution lines.
- A bug fix starts with a test that fails without it. Do not weaken tests, coverage minimums or static analysis.

## Checks

`scripts/limited.py gradle spotlessCheck detekt lintDebug testDebugUnitTest coverageVerification`
