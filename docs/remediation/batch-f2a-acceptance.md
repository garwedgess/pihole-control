# Acceptance review of Batch F2a

24 December 2026. Reviewed by an agent that had taken no part in Batch F2a, by reading code, tests, evidence and history.
It built and ran nothing.

| Finding | Verdict |
|---|---|
| PHC-016 passwords in clear text | Accepted with documented limitations |
| PHC-021 the realm field | Accepted |
| PHC-059 shared HTTP cache | Accepted with documented limitations |
| PHC-097 one damaged row | **Reopened**, then corrected |
| PHC-096 wording of a failed save | Keep open as P3, not blocking: no success is ever claimed |

## Limits of PHC-016

- Where a password could not be converted, its clear text stays until it is converted or deleted.
- A key that exists but cannot be used is never replaced (PHC-098).
- The keyboard may learn a password while it is typed (PHC-047).
- Verified on API 35 only. No Android 7, physical phone or hardware key store.
- The reviewer suspects that asking the key store whether the key exists can answer "no" when the store is failing. Not
  shown, and not changed.

## Found, and what was done

| What | Done |
|---|---|
| A session that could not be stored stayed open (PHC-099) | Corrected in `c883847` |
| PHC-097 still held for some reads: one damaged row could hide all | Corrected in `e043978`: rows are read one by one |
| A key store that does not answer was reported as "the connection was changed" (PHC-100) | Corrected in `e043978` |
| A save that had happened was reported as failed (PHC-101) | Corrected in `e043978` |
| Deleting an old password leaves an empty one without a note (PHC-102) | Open |
| Two generated `toString` functions would print a password. No code that logs them was found | Noted |

The corrections have tests that failed before them. They have not been reviewed again.

## PHC-096

Nothing is saved, the form keeps what was typed, and saved data stays as it was (`ConnectionDaoTest`, a database that
refuses the write). Only the words are wrong, for a new connection and for a rename. Plan: give a failed write its own
message, apart from a failed test. A small change for PA-2 with the other typed errors.
