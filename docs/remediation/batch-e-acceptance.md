# Acceptance review of PA-1 Batch E

Reviewed: `4a3648d`, against the Batch D result `9e0354d`. A reviewer with no part in the work read the code, the tests and the claims, and tried
to break them. The review was read-only: the reviewer built and ran nothing. Defects that were corrected were then reproduced with tests that fail on the
reviewed code ([output](evidence/batch-e-acceptance-failing-before.txt)). Corrections are in `6ef0129`.

## Result

| Finding | Verdict | Why |
|---|---|---|
| PHC-007 | **Accepted with documented limitations** | Every ordinary outage ends by itself. One kind did not: a proxy that refuses for a while (D1), now corrected |
| PHC-008 | **Accepted with documented limitations** | No failure is shown as "disabled". The shield could lag behind the dashboard after an outage (D2), now corrected |
| PHC-015 | **Accepted with documented limitations** | See [below](#is-phc-015-complete). One flash of old numbers remains open as PHC-095 |
| PHC-085 | **Accepted with documented limitations** | Only "all groups are gone" is noticed. If one of several was deleted, the rule keeps the rest and the app says nothing |
| PHC-086, 087 | **Accepted** | |
| PHC-089 | **Accepted** | |
| PHC-088 | Remains open | Does not affect connection validation, the log or the chart |
| Retry also reads the shield | **Accepted with documented limitations** | True for Home. Local DNS and Diagnosis did not do it (D4), now corrected |

Nothing is reopened as a whole and nothing is blocked. The reviewer found no regression that Batch E caused in an earlier batch. These are
recommendations; only the owner accepts a finding.

## Defects found

| | ID | Severity | From Batch E? | Defect | Now |
|---|---|---|---|---|---|
| D1 | PHC-090 | P3 | Yes | A 403 (or a 401 of a proxy) counted as a refused password. Polling waited for the user, even after the network had come back | A 403 is "access denied" and is tried again at the slow pace. When the network returns, one more sign-in is allowed |
| D2 | PHC-091 | P3 | Yes | After an outage each loop recovered at its own time, up to 20 s apart. The shield could be grey while Home was current, and its dialog had no Retry | The first loop that succeeds wakes the others of the same Pi-hole. The dialog still offers Retry only for "sign-in needed"; otherwise Retry is on the screen behind it |
| D3 | PHC-092 | P3 | No | Local DNS and Diagnosis could show Loading for ever, when a refresh failed while the first load was running | A refresh during the first load is a load |
| D4 | PHC-093 | P3 | Partly | Retry on Local DNS and Diagnosis did not wake the shield. Opening these screens sent a refused password again | Retry does. Opening does not sign in again; only Retry does |
| D5 | PHC-094 | P3 | Yes | Home did more work than needed: see [below](#home-22-frames-instead-of-12) | Corrected |
| D6 | PHC-095 | P3 | No | Home, then Logs, then another Pi-hole, then Back after more than 5 s: the numbers of the first Pi-hole can stand under the name of the second for some milliseconds | **Open.** Read from the code, not seen. The obvious correction would show Loading and lose the scroll position on every return. Nothing on Home changes anything on a Pi-hole, and rules, records and messages carry their own Pi-hole |

## 35 requests against 192

- **Measured:** 35 requests for four kinds of data during the outage of 240 s in journey C, counted by the relay between app and Pi-hole.
- **Not measured:** 192. It is arithmetic: 4 kinds × 240 s ÷ 5 s. No version of the app ever sent that. The app before Batch E sent one request per kind and then stopped for good.

So 35 is a measured result, and "35 instead of 192" is a comparison with a theoretical rate, not an improvement over the old app. The table in the Batch E report says "at normal pace it would be 192", which is right but easy to misread.

## Is PHC-015 complete?

| Required by the finding | |
|---|---|
| Data is kept by connection | Yes, since Batch D |
| No emission pairs one connection with the data of another | Yes for everything that is read. D6 is a screen that shows its last picture for a moment |
| Old data is marked | Yes, on every screen with data, with the time it was read |
| A failure cannot make data look newer | Yes. The time belongs to the answer and is only set together with it |
| Missing or invalid times | Cannot occur: the time is taken when the answer arrives, never from the answer |
| Clock changes | No effect. The age comes from a clock that nobody can set |
| Empty and unavailable | Different texts |
| Restart without the Pi-hole | Nothing is saved, so nothing old can look new. There is also nothing to show; saving data was not asked for |

## Home: 22 frames instead of 12

**What it is.** "Total frames rendered" of `dumpsys gfxinfo` over 60 s: pictures that Android drew. It is not the number of recompositions, state
emissions, layout passes or draw calls. Those were not measured, and the report should not have been read as if they were.

**Why there were more.** Every five seconds Home received three emissions (one per part) and the shield one, instead of two together. Each brought a new
age, so the state was never equal to the one before. On top of that, `OverTimeLineChartInfo` was not a data class, so even the same numbers counted as different, and
every emission built all points and labels of both charts again.

**What did not happen:** the charts were not calculated or animated again by their library. It compares the points, and they were equal.

**Now.** The chart data compares by value, and since `1b94789` it holds the samples themselves, so nothing is built per emission. Measured again:

| Home, 60 s, 1,100 queries in the last day, two Pi-holes | Batch E | Now |
|---|---|---|
| Requests | 48 | 48 |
| Pictures drawn | 35 | **16** |
| Processor | 2.9 s | 1.6 s |

One run each on an emulator, so this shows the direction and not an exact factor. The 22 of the Batch E report was measured with nearly empty charts and cannot be compared with it.

**Battery** was not measured, and nothing is concluded about it.

## Where PHC-085 to 089 come from

| | Origin | Status |
|---|---|---|
| PHC-085 | Mixed. Sending group numbers that no longer exist is old. Reporting it silently as success came with Batch D (`7a02571`) | Corrected |
| PHC-086 | Batch D | Corrected |
| PHC-087 | Regression of Batch D | Corrected |
| PHC-088 | Existing | Open |
| PHC-089 | Existing, since December 2024 | Corrected |

The Batch E report says all five "are older than Batch E". True, but three of them came from Batch D.

## Statements of Batch E that were wrong

The report of that time stays as it is.

| Statement | Correction |
|---|---|
| "The note counts minutes with one timer, which only runs while the note is visible" | The timer runs while the screen is visible, also when there is no note |
| [Inventory](polling-inventory.md): "Pull to refresh does not exist either" | Local DNS and Diagnosis have it. Corrected in the inventory |
| "A 401 or 403 from a proxy counts as a refused sign-in" was listed as a known limit | It was a defect (D1) |

## Evidence and tests

- **The fifteen journeys of Batch D** were run on the final build of Batch E. The checksum of the installed app equals the checksum of the file that was built. That the file was built from `4a3648d` rests on the build log, not on something inside the app.
- **872 tests:** most of the timing tests are strong: a real loop in virtual time. Weak spots:

| Weak | Now |
|---|---|
| The colour and symbol of the shield were never checked. Red and green could have been swapped | `BlockingShieldColourTest` |
| `RefreshTimingTest` demanded D1 | Corrected with it |
| Nothing covered 403 and then recovery, loops that recover at different times, a refresh that fails during the first load, or Retry on Local DNS waking the shield | Added |
| "An equal answer does not draw the content again" uses a class made for the test | Stays. `OverTimeLineChartInfo` is compared by value now, which is what the test assumed |
| "At most one read at a time" can hardly fail as written | Stays, and proves little |

- **99.6 % of the lines** of the new logic ran in tests. The review shows what that is worth: D1 was covered completely, by a test that expected the wrong thing.

**Could not be checked by reading:** the number of recompositions, how visible D6 is, and what TalkBack really says when the state of the shield changes.
