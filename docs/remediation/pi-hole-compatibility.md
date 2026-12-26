# Pi-hole compatibility

Minimum supported: **v6.0**. v5 is not supported.

## What was compared

The official images, each a disposable Pi-hole without a route out, on 26 December 2026:

| | Image | Core | Web | FTL |
|---|---|---|---|---|
| Oldest | `pihole/pihole:2025.02.0` | v6.0 | v6.0 | reports `vDev-eaa7dbb` |
| Latest | `pihole/pihole:2026.12.0` | v6.7 | v6.6.2 | v6.9.1 |

`scripts/pihole_probe.py` made the same 76 calls on both, reads and changes. This shows how these two answer those
calls. It says nothing about versions in between, about other installations than the images, or about what the app
does with the answers.

## Result

Every call the app makes today, and every call planned for groups, adlists, gravity, clients, local records, server
information, sessions and backup, exists on both. **v6.0 does not look disproportionately hard to support.**

## Differences that the app has to handle

| Subject | v6.0 | Latest | Rule for the app |
|---|---|---|---|
| Adding what exists (groups, lists) | 201, `processed.errors` says `UNIQUE constraint failed` | 400 `database_error`, hint `The item is already present` | Read `processed.errors` on every success; recognise both texts |
| Renaming a group | The reply holds no group | The reply holds the group | Read the list again; never take the reply as the result |
| `GET /queries` | No `earliest_timestamp` fields | Has them | Optional fields |
| `GET /info/system`, `/info/database` | Fewer fields | More | Optional fields |
| FTL version | Not a version number in this image | A version number | Never compare versions to decide what works |
| `GET /endpoints` | Leaves out some calls that work, such as `GET /groups` | Lists them | Not usable to find out what exists. Ask for the thing and handle 404 |
| `POST /action/flush/network` | Not listed, not tried | Listed, not tried | Out of scope for now |

`PUT` on a list that does not exist **creates it** on both. On a group, v6.7 creates it and v6.0 answers 200 and creates
nothing. So the app reads before it changes, and reads a changed group back. Neither interface takes a condition with
a write (no version or ETag to match), so this cannot prevent a change made between the read and the write. (A later run of the probe, 85 calls on
both.)

On **both**: deleting the group `Default` answers 204 and deletes nothing, so the app must not offer it.

## Capability detection

By behaviour, per call: a 404 `not_found` for a whole resource means "not offered by this Pi-hole", shown on that
screen only, with everything else working. No version table.

## Matrix of features

| Feature | Calls | v6.0 | Latest | Probed |
|---|---|---|---|---|
| Today's screens (dashboard, statistics, log, rules, blocking, local DNS, diagnosis) | as before | yes | yes | reads and writes |
| Groups | `/groups` | yes | yes | add, duplicate, change, rename, delete |
| Adlists | `/lists?type=` | yes | yes | add, duplicate, change, delete, both kinds |
| Gravity | `/action/gravity` | answers | answers | called without a route out; output not compared |
| Clients | `/clients`, `/clients/_suggestions` | yes | yes | add, change, delete; suggestions empty |
| Query paging | `/queries` with `cursor` | yes | yes | one second page |
| CNAME, upstreams | `/config/dns/…` | yes | yes | add, read, delete |
| Server information | `/info/*` | yes | yes | read |
| Backup | `GET /teleporter` | yes | yes | read only; restore not tried |

The app itself ran against both: the device journeys, including groups and lists, passed on v6.0 and v6.7 on
26 December 2026.
