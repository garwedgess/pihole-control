# Acceptance review of Batch F1

24 December 2026. Reviewed by an agent that had taken no part in Batch F1, by reading code, tests, evidence and history. It
built and ran nothing. It found no defect above P3, no way for a typed address to send a password elsewhere, and reopened
nothing.

| Finding | Verdict |
|---|---|
| PHC-006 unknown values in the query log | Accepted with documented limitations |
| PHC-010 chart times | Accepted with documented limitations |
| PHC-013 connection validation | Accepted with documented limitations |
| PHC-023 test before saving | Accepted with documented limitations |
| PHC-030 removed group functions | Accepted |

## Found, and what was done

| What | Done |
|---|---|
| A host name ending in a dot was refused (as before Batch F1) | Corrected |
| A log entry needed fields the app can do without; a Pi-hole that left one out would show an unreadable log | Corrected, except `reply` and its time, which the list shows and sorts by |
| A Cancel arriving after the connection was written left a new form that could never save | Corrected |
| Cancel and Save, repeated, ran several sign-ins at once, each taking a session on the Pi-hole | Corrected: the next test waits for the earlier sign-in |
| "Update" with nothing changed no longer let a refused sign-in be tried again | Corrected |
| A saved address with leading zeros (`192.168.001.010`) can no longer be renamed without rewriting it | Kept: which address it means is not certain |

Each correction has a test that failed before it: the five new tests failed and the other 34 of their classes passed. No
automated test existed for the last row, and none was added.

## Limits to keep in mind

- IPv6 is shown for building URLs and for `::1` in the emulator, not for an address on a network. A link-local address with
  a zone is refused.
- Chart times: the repeated hour when clocks go back is not told apart, and the time zone is not named.
- Some journeys of Batch F1 ran only on the incrementally built APK `d0d2b512`, not on the rebuilt `4cc06931`. The statement
  that two complete builds of the same files differ has no kept hashes and should be read as unproven. F2a records the exact
  APK for every journey.
- The log list shows 24-hour times whatever the phone is set to (older than F1, not a chart).

## Completeness of the coverage report

The class minimum stays. In addition the check now fails when any Kotlin source file is missing from the report with
nothing excluded, so a lost package or class folder is named instead of lowering a count. It was tried by leaving one
package out on purpose. It does not notice one class missing among several in a file, or an exclusion that is too wide; the
exclusions are listed in [coverage-exclusions.md](coverage-exclusions.md).
