# PA-5 roadmap: full Pi-hole management

A proposal. **F1 and F2 are built** and wait for review: [first batch](pa-5-batch-1-report.md). F0 is not: two-factor
sign-in and ending sessions remain. Nothing else starts without the owner's authorisation.

## Basis

- The API description served by a disposable Pi-hole, **Core 6.6, Web 6.6.1, FTL 6.9**, and calls made against it on
  26 December 2026. "Tried" below means called; "described" means only read in the description.
- Pi-hole **v6.0** is the oldest supported (owner decision). It and v6.7 were compared call by call:
  [compatibility](pi-hole-compatibility.md). Pi-hole v5 is out of scope.
- The owner authorised the first feature batch on 26 December 2026, with a review gate after it.

### What the calls showed

| Observation | Consequence |
|---|---|
| Adding several items answers 201 also when some failed; `processed.errors` names them | Every write reads `processed` |
| `/queries` with `cursor` and `start` gives stable pages while new queries arrive; `start` alone shifts | Page with the cursor of the first page |
| With no queries the cursor is -1; sent back, the answer holds a number too large for a `Long` | Never send a cursor of -1 |
| An application password cannot change configuration unless `webserver.api.app_sudo` is on (403), but **can** change rules, blocking and restart DNS | The app cannot call it read-only. Handle 403 by saying which setting refuses |
| Changing a `webserver` setting ended all sessions | Expect to sign in again after configuration changes |
| `GET /auth/app`, `GET /config` and the Teleporter archive contain password hashes or secrets | Never log or cache these answers |
| `/action/gravity` streams plain text with terminal codes; described to refuse a second run with 409 | Progress is text, not a percentage |

## Rules for every feature

Each entry below says only what differs from this.

| Subject | Rule |
|---|---|
| Supported versions | Pi-hole v6 as above. Capability checked as in F0 |
| Authentication | The existing session and its renewal. A repeated write after renewal only where repeating it is harmless |
| Ownership | A form, selection or running operation belongs to the connection it started on, and is dropped or finished there when the connection changes. "All connections" offers no management |
| States | Loading, empty, error with retry, out of date, refused, outcome unknown, partly done ([standards](../development/design-standards.md)) |
| Confirmation | For every deletion, naming the Pi-hole and the items |
| Accessibility | As in the standards: named controls, 48 dp, large text, announced results, no gesture-only action |
| Security | Nothing new stored on the phone. No domains, clients or addresses in release logs. Names encoded as one path segment |
| Tests | Parser and request tests on recorded answers, view model tests, one screen test per screen, a journey for a new screen, the write and its undoing against a real disposable Pi-hole |
| Data | Domain models separate from API answers. No local database for Pi-hole data |

Sizes: S about one screen on known ground, M several screens or new mechanics, L new mechanics with real risk.

## Order

```
F0 ──> F1 groups ──> F2 lists ──> F3 gravity
                 └─> F4 clients ──> F5 bulk assignment
F0 ──> F6 query history ──> F7 query details
F0 ──> F8 DNS records and upstreams
F0 ──> F9 server information ──> F10 actions
                              └─> F11 settings ──> F12 backup ──> F13 restore
```

**Mandatory** for calling the app a management app: F0 to F9. **Recommended:** F10 to F12. **Optional:** F13 and O1 to O4.

F1 to F3 come first because they are the largest gap. F6 does not depend on them and can go earlier if wanted: it
fixes a confirmed defect (PHC-025).

## Mandatory

### F0 Groundwork (M)

| | |
|---|---|
| Benefit | Sign-in works with two-factor, the app does not use up Pi-hole's 16 sessions, and unsupported features say so |
| Today | Sessions are never closed, no two-factor (PHC-040) |
| API | `DELETE /auth` (tried), `POST /auth` with `totp`, `GET /auth/sessions` (tried), `/auth/app`, `/info/version` (tried), `/endpoints` |
| Permissions | Ordinary session |
| Data | Version and capabilities per connection, in memory |
| Screens | A code field or application password advice in the connection form; a notice where a feature is not offered |
| Security | A one-time code is never stored. Prefer an application password, stored like the password today |
| Depends on | – |
| Accept when | Removing or changing a connection ends its session; a Pi-hole with two-factor can be added; a missing endpoint gives a clear notice, not an error |

### F1 Group management (M)

| | |
|---|---|
| Benefit | Different blocking for different devices, without the web page |
| Today | Groups can be read and assigned to rules; none can be created or changed |
| API | `GET`, `POST /groups`; `PUT`, `DELETE /groups/{name}`; `POST /groups:batchDelete` (all tried) |
| Permissions | Ordinary session (an application password could change rules; groups not tried with one) |
| Data | `Group(id, name, comment, enabled, modified)`; renaming is a `PUT` on the old name with the new one |
| Screens | Tools > Groups: list with enable switch, add and edit dialog |
| Pagination | None |
| Confirmation | Deleting says that assignments to the group are lost. The Default group cannot be deleted |
| Depends on | F0 |
| Accept when | Create, rename, switch off and delete show on the web page; names with spaces and `/?#` survive; duplicates are reported |

### F2 Adlist management (M)

| | |
|---|---|
| Benefit | Add, switch off and remove block and allow lists |
| Today | Missing |
| API | `GET`, `POST /lists?type=`; `PUT`, `DELETE /lists/{address}`; `POST /lists:batchDelete` (add, read, delete tried) |
| Data | `Adlist(id, address, type, comment, enabled, groups, domains, invalid, status, updated)` |
| Screens | Tools > Lists: two tabs (block, allow), detail with state of the last download, add dialog with group selection |
| States | Also "added, not yet loaded": a list does nothing until gravity has run, offered from here |
| Security | The address is fetched by the Pi-hole, not the phone. Show it in full before adding; it can hold a token, so never log it |
| Depends on | F1, for group assignment |
| Accept when | An added list is downloaded after F3 and its count and status are shown; assignments match the web page |

### F3 Gravity update (M)

| | |
|---|---|
| Benefit | Apply list changes and see whether they worked |
| Today | Missing; only the number of blocked domains is shown |
| API | `POST /action/gravity` (tried), `/stats/summary` for the last update, `/lists` for results |
| Data | A running operation per connection: lines of output, finished, failed |
| Screens | Tools > Update lists: button, last run, live output |
| States | Running, finished, failed, already running (409), connection lost with result unknown. Survives leaving the screen |
| Confirmation | Say that it can take minutes and use the Pi-hole's internet connection |
| Security | Output can name list addresses: show, never log |
| Depends on | F2; a request without the usual timeout |
| Accept when | A run is followed to its end; leaving and returning shows it; a lost connection never reports success or failure |

### F4 Clients and their groups (M)

| | |
|---|---|
| Benefit | Put a device into a group |
| Today | Missing |
| API | `GET`, `POST /clients`; `PUT`, `DELETE /clients/{client}`; `GET /clients/_suggestions` (add, read, delete tried) |
| Data | `ManagedClient(id, client, name, comment, groups)`; a client is an address, subnet, hardware address, host name or interface |
| Screens | Tools > Clients: list, add from suggestions or typed, edit groups |
| Privacy | Device names and addresses of a household: memory only |
| Confirmation | Removing returns the device to the Default group, and says so |
| Depends on | F1 |
| Accept when | Each form of client is accepted or refused as Pi-hole does; blocking differs as configured, checked once by DNS query |

### F5 Bulk assignment and actions (S)

| | |
|---|---|
| Benefit | Change many rules, lists or clients at once |
| Today | Rule groups one at a time; bulk delete of rules |
| API | `POST /{domains,lists,clients}:batchDelete`; group assignment has **no** bulk call, so one `PUT` per item |
| States | Partly done, by name, with retry of the rest |
| Screens | Actions on the existing selection bar |
| Depends on | F1, F2, F4 |
| Accept when | A failure in the middle leaves a correct list of what changed |

### F6 Query history (L)

| | |
|---|---|
| Benefit | Look at more than the newest entries, and filter the whole history |
| Today | Newest N only, status filtered on the phone after the limit (PHC-025) |
| API | `GET /queries` with `cursor`, `start`, `length`, `from`, `until`, `domain`, `client_ip`, `client_name`, `upstream`, `type`, `status`, `reply`, `dnssec`, `disk`; `*` as wildcard; `/queries/suggestions` (paging, domain wildcard, status tried) |
| Data | Pages keyed by connection, filter and cursor. A bounded window in memory, never the whole history |
| Screens | Logs: loads more at the end; filter sheet sends every filter to the Pi-hole; "newest" button |
| States | Loading more, failed to load more (keeps what is there), end reached, older than the database holds |
| Pagination | Fixed page size; cursor of the first page; `disk=true` only for ranges older than what is in memory |
| Security | As logs today. Filters restored after process death hold domains: keep the existing rule for saved state |
| Depends on | F0. Live refresh must not move the page being read |
| Accept when | Paging through 10,000 queries shows each once while new ones arrive; a filter finds entries older than the first page; memory stays flat |

### F7 Query details and "why" (S)

| | |
|---|---|
| Benefit | See why a domain was blocked and fix it from there |
| Today | A row shows domain, client, type and status |
| API | Fields of `/queries` (`status`, `reply`, `upstream`, `dnssec`, `cname`, `list_id`, `ede`); `GET /search/{domain}` (tried) |
| Screens | Bottom sheet from a row: details, matching rules and lists, "allow" or "deny" |
| Confirmation | Adding a rule shows domain and Pi-hole first |
| Depends on | F6; F2 to name lists |
| Accept when | Unknown statuses and types are shown, not dropped; the rule added matches the row |

### F8 DNS records and upstreams (M)

| | |
|---|---|
| Benefit | Manage aliases and choose resolvers |
| Today | Local A/AAAA records complete; no CNAME, upstreams only as statistics |
| API | `/config/dns/cnameRecords` (add, read, delete tried), `/config/dns/upstreams` (read tried), `PUT`/`DELETE /config/{element}/{value}`, `PATCH /config` |
| Permissions | Configuration access: refused to application passwords by default |
| Data | `CnameRecord(alias, target, ttl?)`, `Upstream(address, port)` |
| Screens | Local DNS gets a second tab; Tools > Upstream DNS |
| Confirmation | Upstreams: what is removed and added; the last upstream cannot be removed |
| Security | A wrong upstream stops DNS for the whole network. Validate, and check blocking status afterwards |
| Depends on | F0 |
| Accept when | Duplicate aliases and loops are reported as Pi-hole reports them; an upstream change is read back before success is shown |

### F9 Server information and diagnostics (S)

| | |
|---|---|
| Benefit | Versions, load, database and problems at a glance |
| Today | Diagnosis messages only |
| API | `/info/version`, `system`, `host`, `database`, `ftl`, `sensors`, `messages/count` (all tried) |
| Screens | Tools > Server: read-only sections. A badge on Diagnosis |
| Privacy | Host details are shown, not stored |
| Depends on | F0 |
| Accept when | Missing values (no sensors, no remote version) are handled |

## Recommended

### F10 Server actions (S)

| | |
|---|---|
| Benefit | Restart DNS or clear data when something is wrong |
| API | `/action/restartdns` (tried), `/action/flush/logs`, `/action/flush/network` (described) |
| Permissions | `webserver.api.allow_destructive` can switch them off |
| Screens | Bottom of Tools > Server |
| Confirmation | Says what is interrupted or lost. Flush cannot be undone |
| States | Restarting, then reachable again or not |
| Depends on | F9 |
| Accept when | Never repeated automatically; an unknown outcome is reported as unknown |

### F11 Settings (L)

| | |
|---|---|
| Benefit | Change common options: query logging, privacy level, DNSSEC, rate limit, blocking mode |
| Today | Missing |
| API | `GET /config?detailed=true` (tried), `PATCH /config`, `/config/_properties` |
| Permissions | Configuration access. Some settings are fixed by the environment and cannot be changed |
| Data | A **chosen list** of settings with types, not a generic editor |
| Screens | Tools > Pi-hole settings, grouped |
| Confirmation | For anything that restarts DNS, lowers privacy or changes resolution |
| Security | No web server, TLS, password, file path or raw dnsmasq settings |
| Depends on | F9 |
| Accept when | Read-only settings are shown as such; each offered setting is changed and restored against a real Pi-hole |

### F12 Backup export (S)

| | |
|---|---|
| Benefit | A copy of the Pi-hole's setup on the phone |
| API | `GET /teleporter` (tried, returns a zip); described as refused to application sessions |
| Screens | Tools > Server > Export, saving through the system file picker |
| Confirmation | Warns that the file holds password hashes, clients and domains |
| Security | Streamed to the chosen file; never in app storage, logs or automatic backups |
| Depends on | F9 |
| Accept when | The file imports on a second disposable Pi-hole |

## Optional

### F13 Restore (L)

| | |
|---|---|
| Benefit | Bring a setup back from the phone |
| API | `POST /teleporter`, multipart, with a choice of parts (described) |
| Confirmation | Shows the parts and the target, asks for the Pi-hole's name to be typed |
| Security | Overwrites configuration, possibly passwords and the certificate. Offer an export first |
| States | Uploading, restarting, sign-in no longer accepted, outcome unknown |
| Depends on | F12 |
| Accept when | Tried end to end on disposable Pi-holes, including a damaged file and one from another version. **Not recommended before the rest is stable** |

### Others

| | Feature | API | Size | Note |
|---|---|---|---|---|
| O1 | Long-term statistics by date range | `/stats/database/*`, `/history/database` | M | After F6 |
| O2 | DHCP leases, then DHCP settings | `/dhcp/leases`, `/config` | S, then L | Leases read-only first. Wrong settings take the network down |
| O3 | Network devices | `/network/devices` | S | Helps F4 |
| O4 | Pi-hole's own log files | `/logs/*` | S | Support use only |

Not offered by the API and so not planned: updating or restarting the Pi-hole machine.

## Before F1

- Record fixtures from Pi-hole v6.0 and the latest release.
- Test devices: the findings that need a physical phone stay open ([checklist](physical-device-checklist.md)).
- PA-4 (design) is not required first: new screens follow the standards.
