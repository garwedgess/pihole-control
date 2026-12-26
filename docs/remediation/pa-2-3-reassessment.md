# PA-2/3: prerequisites and reassessment

Done on 25 December 2026, before any change, against `e2ce373`. The audit is unchanged.

## Prerequisites

| Prerequisite | State |
|---|---|
| PA-1 accepted with documented limitations | Yes, by the owner |
| No open original P0 or P1 finding | Yes. PHC-017 accepted by the owner with documented limitations |
| Final PA-1 runtime verification | Done within its limitations, on `23ddf77` ([report](pa-1-acceptance.md)) |
| Hosted CI on the PA-1 revision `e2ce373` | All four jobs of the draft pull request passed |
| Draft pull request signed or published nothing | The release build was unsigned and no APK was uploaded. A signed build was a separate manual run that the owner approved |
| Outgoing history sanitised | [history-rewrite.md](history-rewrite.md); the outgoing commits and documents were scanned before the push |
| Safeguards | `limited.py check` passes, no stop is waiting, no lab container is left |

## Classification of what is open

Classes: **fix** (still applies, corrected in this phase), **test** (corrected by tests or tooling in this phase),
**later** (belongs to a named later phase), **decision** (needs the owner), **limit** (cannot be corrected in the app).

| ID | Sev | Found in the code now | Class | Batch or phase |
|---|---|---|---|---|
| PHC-019 | P2 | Every screen has its own double-press handler, also Settings; tab taps push entries and the selected tab never matches | fix | AT-2 |
| PHC-020 | P2 | Rotation is solved. Nothing survives process death | fix: connection form without secrets, log filters and search. Rule and record dialogs are not restored: they belong to one Pi-hole and hold little input | AT-2 |
| PHC-022 | P2 | Changes, the connection list and the first load of Local DNS and Diagnosis put `Throwable.message` on screen | fix | AT-2 |
| PHC-024 | P2 | Sheet changes are solved. Search has no debounce | fix | AT-2 |
| PHC-025 | P2 | No paging; status is filtered on the phone | later: needs the paging design | PA-5 |
| PHC-026 | P2 | App-bar actions and pickers exist only inside loaded content | fix | AT-2 |
| PHC-027 | P2 | Percentages divide by the sum of the returned rows | fix | AT-1 |
| PHC-028 | P2 | A replacement is two requests (the API has no other way). A bulk delete gives a count | fix: name what was not deleted. Limit: the two requests | AT-2 |
| PHC-031 | P2 | Charts have no semantics; colours are hashed | fix: text for TalkBack. Later: colours | AT-2; PA-4 |
| PHC-032 | P2 | Controls without names remain | fix | AT-2 |
| PHC-033 | P2 | Card and label colours are below 4.5:1 | later: changes the look | PA-4 |
| PHC-034 | P2 | Settings, Tools and dialogs do not scroll | fix: make them scroll | AT-2 |
| PHC-035 | P2 | No window size handling | later | PA-4 |
| PHC-036 | P2 | `isDark` compares `toString()` | fix | AT-1 |
| PHC-037 | P2 | The picker's UTC midnight is read in the local zone | fix | AT-1 |
| PHC-039 | P2 | No R8 | later: needs its own runtime pass | PA-6 |
| PHC-040 | P2 | No logout, no TOTP | later: sign-in work | PA-5 |
| PHC-041 | P2 | Permission screen and two lists are not drawn in tests | test | AT-3 |
| PHC-042 | P2 | No end-to-end suite in the repository | test | AT-4 |
| PHC-043 | P2 | Six domain files import `data` or `presentation`; `data` imports `presentation` once | fix | AT-1 |
| PHC-044 | P2 | Partly gone with F2b and F1. Dropdown, selection toggling and dialog patterns are repeated | fix what is real duplication | AT-1 |
| PHC-046 | P2 | "Disconnected" for a Pi-hole that is only not selected; deletion waits for the snackbar | fix | AT-2 |
| PHC-047 | P2 | Password fields use the text keyboard | fix | AT-1 |
| PHC-049 | P2 | Refreshing no longer depends on it. The banner still follows `activeNetwork` | runtime verification on a phone | Physical device |
| PHC-050 | P3 | Literals in Compose code, counts without plurals, fixed date formats | fix literals and plurals with the error texts. Later: translations | AT-2 |
| PHC-051, 088 | P3 | Conflated channel, collected without regard to the lifecycle: a result that arrives on another tab is lost | fix | AT-2 |
| PHC-052 | P3 | Mixed vocabulary | later | PA-4 |
| PHC-053 | P3 | Unused colour sets, resources and fixtures | fix | AT-1 |
| PHC-054 | P3 | Splash installed inside composition | fix | AT-1 |
| PHC-055 | P3 | Guava advisory to be checked against the current dependency tree | fix only the advisory | AT-1 |
| PHC-056 | P3 | Licence, privacy text, version code | decision, release work | PA-7 |
| PHC-057, 058 | P3 | Unused engine and manifest override | fix | AT-1 |
| PHC-060 | P3 | One test can time out under load | test | AT-3 |
| PHC-066 | P3 | A little logic is excluded from coverage | test | AT-3 |
| PHC-079, 083 | P3 | Race and rewriting proxy, neither visible to the app | limit | – |
| PHC-084 | P3 | A message is dismissed by a number that Pi-hole reassigns | fix: read it again first | AT-2 |
| PHC-095 | P3 | The dashboard state is replayed before the new selection is known | fix | AT-2 |
| PHC-096 | P3 | A failed write is reported as a failed test | fix | AT-2 |
| PHC-098 | P3 | An unusable key is never replaced | decision: the reset destroys every stored password | Owner |
| PHC-102 | P3 | Deleting a clear-text password asks nothing | fix | AT-2 |
| PHC-111 | P3 | "Retry" saves the form after a failed deletion | fix | AT-2 |
| PHC-112 | P3 | An unreadable row is invisible and may be selected | fix | AT-2 |
| PHC-113 | P3 | Certificate dialog wording | fix | AT-1 |
| PHC-114 | P3 | Android 7.0 offers only P-256 | limit (platform) | – |

PHC-104 was corrected in PA-1.

## Order

1. **AT-1**: layer boundaries (PHC-043), duplication and dead code (044, 053, 057, 058, 055), small correctness faults
   that do not depend on anything else (027, 036, 037, 047, 054, 113). The boundaries come first, because the later
   batches change the same view models.
2. **AT-2**: errors as resources (022, 096, 050), navigation and events (019, 095, 051, 088), restoration (020), Logs
   (024, 026), management results (028, 084, 102, 111, 112, 046), accessibility and scrolling (031, 032, 034).
3. **AT-3**: tests per view model and screen, coverage, 041, 060, 066.
4. **AT-4**: end-to-end suite in the repository (042), lab fixtures, design standards, PA-5 proposal.

Each fault gets a test that fails without the correction. Stop rules of the brief apply.

## After AT-2

Verified by execution: unit tests, detekt, Spotless and Android lint pass; the instrumented tests pass on an
Android 15 emulator (12 of 12); the journeys below were run on that emulator against two disposable Pi-holes.
Coverage was not measured again after AT-2. The signed release build and Android 7 are left to the final
verification. Nothing here has been independently reviewed yet.

| Result | Findings |
|---|---|
| Corrected | PHC-019, 020, 022, 024, 026, 034 (scrolling), 046, 050 (text in resources), 051, 084, 088, 095, 096, 102, 111, 112 |
| Corrected in part | PHC-028 (names what a bulk deletion left), PHC-031 (the donut chart is named), PHC-032 (unnamed controls named; no screen reader run) |
| Also found and corrected | Back on the first-connection screen led nowhere |

Emulator journeys: add two connections; delete one, leave the app, return and undo; each tab keeps its own
history and back goes Home first; search and filter the log, and open the time picker over an empty one; end the
process and return to the Logs tab with its search; end it on a half-filled connection form, which comes back
without the password and says so; reach every setting in landscape; damage a stored connection and remove it from
the Connections screen. No crash or ANR.

Limits that remain:

- Replacing a rule or record is still two requests, as the Pi-hole API offers no other way (PHC-028).
- A diagnosis message could change between being read again and being dismissed (PHC-084).
- "Active" says which connection is selected, not whether it can be reached (PHC-046).
- After process death, rule and record dialogs do not come back, and a typed password must be typed again.
- If the damaged connection was the selected one, the dashboard only says it could not load; the Connections
  screen is where it is named and removed.
- Chart colours, large-text dialog buttons and the navigation bar at 200% text belong to PA-4.
