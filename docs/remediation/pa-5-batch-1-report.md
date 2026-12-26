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
| Changing something that was removed, which a Pi-hole would create again | Read first; nothing is sent when it is gone by then |
| Undoing someone else's edit | Read first; a change or deletion is refused when the item was edited since the user saw it |
| Leaving a screen just after confirming a change | The change is still made; see below |
| Two changes of one item at once | A row takes no other change until the first is done and the list was read again |
| A list saved without all its groups | Said so, on adding and on changing |
| Turning off the Default group | Asked first, from its switch and from its form. It cannot be deleted |
| A form that fails | Stays open with the input and the reason |
| A repeated write after a session expired or a connection broke | As before: reported as unknown, not repeated blindly |

**This is a check followed by a write, not a conflict-proof one.** The API has no conditional write, so what someone
else does between the app's read and its write is not seen:

- a list removed in that moment is created again by the `PUT`, and reported as saved;
- a group removed or renamed in that moment may be created again on v6.7 (v6.0 creates nothing);
- an edit made in that moment is overwritten, and one made before a deletion's write is deleted with the item.

## A confirmed change and leaving the screen

A change that was confirmed (a switch, a deletion, a saved form, a new rule or record, a bulk action) runs on the
application's own scope, so ordinary navigation does not cancel it. It stays addressed to the Pi-hole it was confirmed
for. A group or a list takes no other change until this one has ended, also on a screen opened again meanwhile, and
that screen then reads again. The other screens do neither: see the limitations.

| State | What the user is told |
|---|---|
| Ended while the screen is shown, or is kept behind another tab | As before; a kept screen shows it on return |
| Succeeded after the screen was closed | Nothing; the next read shows it |
| Failed or outcome unknown after the screen was closed | A message over whatever is shown |

Nothing is stored or repeated. **Not covered:** Android ending the process, which ends the change with it; whether it
reached the Pi-hole is then seen from the list. Switching blocking on or off (with its own cancel) and changes to the
saved connections keep the ownership they had.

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
| Leaving a screen at once after a change can drop it before it is sent | Minor | Corrected, see above |

A second review of those corrections found no blocking defect and these:

| Finding | Severity | Correction |
|---|---|---|
| A row unlocked before the list had been read again when another read replaced that one | Should fix | Waits for the read that finishes |
| A list was claimed saved when only its groups were to change and nothing had | Should fix | Claimed only if what is stored changed |
| Retrying a refused edit could not succeed, and the message did not say so | Minor | Says to close and check |
| A group or list edited by someone else was deleted all the same | Should fix | Refused |
| The text claimed more protection than a read before a write gives | Minor | Stated as above |
| The delete warning left out what happens to whoever had no other group | Minor | Added |

A third review, of these, found no blocking defect:

| Finding | Severity | Correction |
|---|---|---|
| "A message over whatever is shown" is true only of a closed screen | Should fix | Stated as above |
| Two changes of one Local DNS record at once, the second from a reopened screen, could leave both new records | Should fix | One replacement at a time, and none when the original is gone |
| The lock and re-read were described as covering every screen | Should fix | Stated as above |
| The second of two additions from closed screens did not have the list read again | Minor | Each addition counted |
| Nothing showed that a failure is told only once | Minor | Test added |
| "Close this" appeared where there was nothing to close | Minor | Reworded |

The corrections of this third review have not been reviewed by someone else.

## Verification

All on 26 December 2026.

| Check | Result |
|---|---|
| Formatting, detekt, Android lint | Passed |
| Unit tests | 1,216, none failed or skipped (PA-2/3: 1,128) |
| Coverage minimums | All met, none lowered |
| Debug, device test and release builds | Built; the release one signed with a throwaway key |
| Device journeys, emulator, Pi-hole v6.0 | 3 of 3 passed |
| Device journeys, emulator, Pi-hole v6.7 | 3 of 3 passed |

| Coverage | Line | Branch | PA-2/3 baseline |
|---|---|---|---|
| **Eligible** | **92.6%** (6,975 of 7,529) | **85.1%** (2,768 of 3,252) | 91.7% / 84.7% |
| Domain | 98.9% | 93.0% | 98.8% / 92.9% |
| ViewModels | 97.4% | 85.3% | 96.8% / 85.4% |
| Networking and sessions | 97.1% | 93.1% | 97.0% / 93.1% |
| Repositories and data | 91.6% | 91.6% | 91.0% / 91.9% |
| Everything else | 86.9% | 74.0% | 84.7% / 70.7% |

**Screen files**, measured apart with `scripts/screen_coverage.py` ([method](coverage.md#reproducing-the-screen-figure)):
83.0% of lines (4,202 of 5,061), against 81.9% at the end of PA-2/3.

The device journeys add, change, switch and delete groups and lists and read each result back from the Pi-hole. One
slows the way to the Pi-hole, leaves the screen before the request is sent and checks that the change is still made. It
was also run against the app as it was before the correction, on v6.0, where it failed: the change was never made.

Screens, from the emulator against a disposable Pi-hole: [Tools](evidence/pa5-batch1/tools.png),
[groups](evidence/pa5-batch1/groups.png), [group form](evidence/pa5-batch1/group-form.png),
[lists](evidence/pa5-batch1/lists.png), [new list](evidence/pa5-batch1/list-add.png),
[a list](evidence/pa5-batch1/list-edit.png), [deleting it](evidence/pa5-batch1/list-delete.png).

## Limitations

- No search or multiple selection in either screen.
- A new list blocks nothing until the Pi-hole updates its lists (gravity). The app cannot start that yet.
- An open form is not restored after Android ends the process, which the design standards ask for.
- Rules, Local DNS, diagnosis and the query log, opened again while an earlier change is still running, show what they
  read and are not read again when it ends. A change made from such an outdated entry is not always refused: a filter
  rule saved from one overwrites what the earlier change did, as a rule is only checked to still exist. Deleting a Local
  DNS record while a change of it is still running can leave the changed record.
- A failure that arrives in the fraction of a second while a screen is closing can go unshown.
- A change still running when Android ends the process is not resumed, and nothing records that it was running.
- Two-factor sign-in and ending sessions (roadmap F0) are not part of this batch.
- A Pi-hole without one of these interfaces shows the ordinary "not found" error on that screen; no version of the two
  tested lacks one.
- Not tried on a physical phone.

## Proposed next batch

1. **Update lists (gravity)**, F3: without it an added list does nothing until the Pi-hole's own weekly update.
2. **Ending sessions and two-factor sign-in**, F0: the app still uses up session places (PHC-040).

Not started.
