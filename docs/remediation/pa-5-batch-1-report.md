# PA-5, first batch: groups and lists

Waiting for the owner's review. The second batch is not started. Release verdict: **HOLD**.

## What can be done now

Under **Tools > Blocking**, for the selected Pi-hole:

- **Groups**: see them, add, rename, comment, switch on and off, delete.
- **Lists**: block and allow lists on two tabs; add, comment, assign to groups, switch on and off, delete; see how the
  last download of each went.

Where these sit, and where the rest of PA-5 will go: [navigation](../development/navigation.md).

## How changes are kept safe

| Risk | What the app does |
|---|---|
| Another Pi-hole is selected while a dialog is open | The change goes to the Pi-hole the dialog was opened for, which it names |
| Changing something that was removed, which a Pi-hole would create again | Read first; nothing is sent when it is gone |
| Undoing someone else's edit | Read first; a change is refused when the item was edited since the user saw it |
| Two changes of one item at once | A row takes no other change until the first is done and the list was read again |
| A list saved without all its groups | Said so, on adding and on changing |
| Turning off the Default group | Asked first, from its switch and from its form. It cannot be deleted |
| A form that fails | Stays open with the input and the reason |
| A repeated write after a session expired or a connection broke | As before: reported as unknown, not repeated blindly |

Between the read and the write there is a moment in which someone else's change can still be lost. The API offers no
way to close it.

## Independent review

A reviewer that did not write the code read it, without running anything. All findings below were confirmed, and each
of the first four got a test that failed before the correction.

| Finding | Severity | Correction |
|---|---|---|
| The edit form turned the Default group off without asking | Blocking | It asks, and cancelling returns to the form |
| A change overwrote what someone else had edited | Should fix | Refused |
| A change that lost a removed group did not say the list was saved | Should fix | Said so |
| A save or delete could overlap another change of the same item | Should fix | One at a time |
| The add button covered the switch of the last row | Should fix | Space below the list |
| An unreadable list after a database error was claimed as saved | Minor | Nothing is claimed |
| An empty list could not be pulled to refresh | Minor | It scrolls |
| The chosen groups in the menu were not announced by TalkBack | Minor | Marked as selected |
| Leaving a screen at once after a change can drop it before it is sent | Minor | **Open**, see below |

The corrections have not been reviewed again by someone else.

## Verification

All on 26 December 2026.

| Check | Result |
|---|---|
| Formatting, detekt, Android lint | Passed |
| Unit tests, clean build | 1,190, none failed or skipped (PA-2/3: 1,128) |
| Coverage minimums | All met, none lowered |
| Debug, device test and release builds | Built; the release one signed with a throwaway key |
| Device journeys, emulator, Pi-hole v6.0 | 2 of 2 passed |
| Device journeys, emulator, Pi-hole v6.7 | 2 of 2 passed |

| Coverage | Line | Branch | PA-2/3 baseline |
|---|---|---|---|
| **Eligible** | **92.7%** (6,861 of 7,398) | **84.9%** (2,715 of 3,198) | 91.7% / 84.7% |
| Domain | 98.9% | 93.0% | 98.8% / 92.9% |
| ViewModels | 97.2% | 84.9% | 96.8% / 85.4% |
| Networking and sessions | 97.1% | 93.1% | 97.0% / 93.1% |
| Repositories and data | 91.6% | 91.5% | 91.0% / 91.9% |
| Everything else | 87.2% | 73.3% | 84.7% / 70.7% |

**Screen files.** The selection behind the baseline of 81.8% could not be reproduced, so it is not compared. Measured as
the files under `view/` and `components/` in the raw report, before and now: 71.5% and 73.2% of lines.

The device journey adds, changes, switches and deletes groups and lists and reads each result back from the Pi-hole.

Screens, from the emulator against a disposable Pi-hole: [Tools](evidence/pa5-batch1/tools.png),
[groups](evidence/pa5-batch1/groups.png), [group form](evidence/pa5-batch1/group-form.png),
[lists](evidence/pa5-batch1/lists.png), [new list](evidence/pa5-batch1/list-add.png),
[a list](evidence/pa5-batch1/list-edit.png), [deleting it](evidence/pa5-batch1/list-delete.png).

## Limitations

- No search or multiple selection in either screen.
- A new list blocks nothing until the Pi-hole updates its lists (gravity). The app cannot start that yet.
- An open form is not restored after Android ends the process, which the design standards ask for.
- Leaving a screen immediately after flipping a switch or confirming a deletion can cancel the change before it is
  sent. The list shows the truth on return.
- Two-factor sign-in and ending sessions (roadmap F0) are not part of this batch.
- A Pi-hole without one of these interfaces shows the ordinary "not found" error on that screen; no version of the two
  tested lacks one.
- Not tried on a physical phone.

## Proposed next batch

1. **Update lists (gravity)**, F3: without it an added list does nothing until the Pi-hole's own weekly update.
2. **Ending sessions and two-factor sign-in**, F0: the app still uses up session places (PHC-040).

Not started.
