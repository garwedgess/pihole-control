# 13. Findings register

Canonical list. Other documents refer to these IDs. Audited revision `b801acf3d399fcbca0d361cd8f165f559b95af21`. The same data is in [findings.json](findings.json).

**56 findings: 3 P0, 15 P1, 31 P2, 7 P3.**

Severity: P0 = credential exposure, wrong-target or unconfirmed destructive action. P1 = wrong result, crash or serious weakness in normal use. P2 = medium. P3 = low.

Verification status: *Reproduced* means seen in the running app, a test Pi-hole, a build or a probe test. *Confirmed* means the code leaves no other outcome, but it was not run. Complexity: S up to a day, M a few days, L a week or more.

| ID | Severity | Finding | Status | Phase |
|---|---|---|---|---|
| [PHC-001](#phc-001) | P0 | "Confirm" on the rule details dialog deletes the rule immediately | Reproduced defect | PA-1 |
| [PHC-002](#phc-002) | P0 | Expired sessions are renewed against the active instance, not the instance that returned 401 | Reproduced defect | PA-1 |
| [PHC-003](#phc-003) | P0 | Release builds write the Pi-hole password and session ids to the system log | Reproduced defect | PA-1 |
| [PHC-004](#phc-004) | P1 | Regex rules containing "+" are edited or deleted under the wrong name | Reproduced defect | PA-1 |
| [PHC-005](#phc-005) | P1 | The Disable dialog can disable blocking indefinitely or for the wrong time | Reproduced defect | PA-1 |
| [PHC-006](#phc-006) | P1 | One unusual DNS query makes the whole query log unusable | Reproduced defect | PA-1 |
| [PHC-007](#phc-007) | P1 | Automatic refresh stops for good after a single failure | Reproduced defect | PA-1 |
| [PHC-008](#phc-008) | P1 | An unreachable Pi-hole is shown as "blocking disabled" | Reproduced defect | PA-1 |
| [PHC-009](#phc-009) | P1 | "All connections" enable/disable stops at the first failure and reports nothing | Reproduced defect | PA-1 |
| [PHC-010](#phc-010) | P1 | Time labels on the "Queries over the last 24 hours" chart are wrong | Reproduced defect | PA-1 |
| [PHC-011](#phc-011) | P1 | Bottom navigation hides on screens that do not scroll, and can disappear completely | Reproduced defect | PA-4 |
| [PHC-012](#phc-012) | P1 | The refresh interval dialog crashes on empty input and accepts 0 | Reproduced defect | PA-1 |
| [PHC-013](#phc-013) | P1 | The connection form crashes on an empty port and rejects valid hosts | Reproduced defect | PA-1 |
| [PHC-014](#phc-014) | P1 | A rule can be saved with no group, so it applies to nobody | Reproduced defect | PA-1 |
| [PHC-015](#phc-015) | P1 | Offline, a newly selected instance shows the previous instance's data | Reproduced defect | PA-1 |
| [PHC-016](#phc-016) | P1 | Pi-hole and proxy passwords are stored in clear text | Reproduced defect | PA-1 |
| [PHC-017](#phc-017) | P1 | "Trust all certificates" removes all protection from HTTPS | Confirmed defect | PA-1 |
| [PHC-018](#phc-018) | P1 | The coverage report measures 135 lines, so coverage is unknown to CI | Reproduced defect | PA-0 |
| [PHC-019](#phc-019) | P2 | Back does not go back: Settings and tabs intercept it, and tabs stack up | Reproduced defect | PA-2 |
| [PHC-020](#phc-020) | P2 | Rotation discards unsaved connection edits; process death loses all form and filter state | Reproduced defect | PA-2 |
| [PHC-021](#phc-021) | P2 | The Basic Auth realm field edits the username | Reproduced defect | PA-1 |
| [PHC-022](#phc-022) | P2 | Error handling exposes raw exceptions and replaces good data | Reproduced defect | PA-2 |
| [PHC-023](#phc-023) | P2 | Editing a connection is unchecked, clears the session and can be overwritten | Confirmed defect | PA-1 |
| [PHC-024](#phc-024) | P2 | Logs re-query on every keystroke and on unrelated sheet changes | Reproduced defect | PA-2 |
| [PHC-025](#phc-025) | P2 | Logs load only the newest rows and filter status after the limit | Confirmed defect | PA-5 |
| [PHC-026](#phc-026) | P2 | Filter, search and date controls depend on the log having loaded | Confirmed defect | PA-2 |
| [PHC-027](#phc-027) | P2 | Top-list percentages are shares of the list, not of all queries | Confirmed defect | PA-1 |
| [PHC-028](#phc-028) | P2 | Edits and bulk deletes can half-finish | Confirmed defect | PA-1 |
| [PHC-029](#phc-029) | P2 | Changes are not tied to the instance they were chosen on | Potential risk | PA-2 |
| [PHC-030](#phc-030) | P2 | Group requests cannot renew an expired session | Confirmed defect | PA-1 |
| [PHC-031](#phc-031) | P2 | Charts are hard to tell apart and silent to TalkBack | Reproduced defect | PA-4 |
| [PHC-032](#phc-032) | P2 | Key controls have no name for screen readers | Reproduced defect | PA-4 |
| [PHC-033](#phc-033) | P2 | Text on the summary cards and coloured labels is too faint | Reproduced defect | PA-4 |
| [PHC-034](#phc-034) | P2 | Large text and landscape make parts of the app unusable | Reproduced defect | PA-4 |
| [PHC-035](#phc-035) | P2 | No layout for tablets or foldables | Missing functionality | PA-4 |
| [PHC-036](#phc-036) | P2 | Dark mode is misdetected with dynamic colours | Confirmed defect | PA-4 |
| [PHC-037](#phc-037) | P2 | The log date filter can be a day off | Confirmed defect | PA-1 |
| [PHC-038](#phc-038) | P2 | Unused camera and barcode libraries make up about half the app | Reproduced defect | PA-1 |
| [PHC-039](#phc-039) | P2 | Release build is not shrunk or optimised | Confirmed defect | PA-6 |
| [PHC-040](#phc-040) | P2 | Sessions are never closed; two-factor login is not supported | Missing functionality | PA-5 |
| [PHC-041](#phc-041) | P2 | Local DNS, Diagnosis and the permission screen have no tests | Reproduced defect | PA-3 |
| [PHC-042](#phc-042) | P2 | No end-to-end, contract or screen tests | Missing functionality | PA-3 |
| [PHC-043](#phc-043) | P2 | The domain layer depends on the presentation and data layers | Architectural concern | PA-2 |
| [PHC-044](#phc-044) | P2 | Repeated code for trust selection, dialogs, selection and log enums | Technical debt | PA-2 |
| [PHC-045](#phc-045) | P2 | CI does not run on pull requests or check formatting | Confirmed defect | PA-0 |
| [PHC-046](#phc-046) | P2 | Connection status wording and delayed deletion mislead | Reproduced defect | PA-1 |
| [PHC-047](#phc-047) | P2 | The password field allows keyboard suggestions | Reproduced defect | PA-1 |
| [PHC-048](#phc-048) | P2 | Clear-text HTTP is allowed for every host without a warning | Confirmed defect | PA-1 |
| [PHC-049](#phc-049) | P2 | A LAN with no internet may be treated as offline | Unverified hypothesis | PA-6 |
| [PHC-050](#phc-050) | P3 | Hard-coded English text, no translations | Confirmed defect | PA-4 |
| [PHC-051](#phc-051) | P3 | Side effects can be lost | Potential risk | PA-2 |
| [PHC-052](#phc-052) | P3 | Mixed terms and message styles | Subjective design recommendation | PA-4 |
| [PHC-053](#phc-053) | P3 | Unused theme sets, strings and code | Confirmed defect | PA-2 |
| [PHC-054](#phc-054) | P3 | Splash activity works around the platform splash | Confirmed defect | PA-2 |
| [PHC-055](#phc-055) | P3 | Outdated dependencies | Confirmed defect | PA-6 |
| [PHC-056](#phc-056) | P3 | Project housekeeping before publishing | Confirmed defect | PA-8 |

<a id="phc-001"></a>
## PHC-001 (P0): "Confirm" on the rule details dialog deletes the rule immediately

| Field | Detail |
|---|---|
| Files | `…/presentation/filters/view/components/dialogs/DisplayFilterRuleDetailsDialog.kt:130-138`<br>`…/presentation/filters/view/FiltersScreen.kt:92`<br>`…/presentation/filters/viewmodel/FiltersViewModel.kt:65-68,111-113` |
| Category | Destructive action |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Filters → rule details |
| Current behaviour | Tapping a rule opens a read-only details dialog with the buttons Cancel, Edit and Confirm. Confirm deletes the rule from the Pi-hole with no further question. |
| Expected behaviour | The button says Delete, looks destructive, and asks for confirmation naming the rule. |
| Root cause | The button reuses `delete_filter_dialog_confirm_btn` ("Confirm") and is wired to `OnDeleteFilterRuleConfirmed`. The confirmation dialog raised by `OnDeleteFilterRuleClick` exists but nothing in the UI sends that event. |
| Evidence | Emulator, disposable Pi-hole v6: opened `bravo-rule24.example`, tapped Confirm, rule gone from `GET /api/domains`. The dialog, shown for another rule: `evidence/rule-details-confirm.png`. |
| User impact | Anyone closing the dialog with the affirmative button loses an allow or deny rule. Only a toast afterwards tells them. |
| Maintenance impact | The existing unit tests pass because they test the unreachable path. |
| Recommended solution | Label it Delete and send `OnDeleteFilterRuleClick`, which already shows the right dialog. |
| Alternatives | Undo snackbar instead of a confirmation. |
| Complexity | S |
| Regression tests | Compose test: tapping Delete in details shows the confirmation and performs no request; confirming performs exactly one DELETE. |
| Dependencies | None |
| Acceptance criteria | No single tap from the details dialog can delete a rule. |
| Roadmap phase | PA-1 |

<a id="phc-002"></a>
## PHC-002 (P0): Expired sessions are renewed against the active instance, not the instance that returned 401

| Field | Detail |
|---|---|
| Files | `…/data/network/SessionIdAuthenticator.kt:22-56`<br>`…/di/NetworkModule.kt:55-91`<br>`…/domain/usecases/app/DisableAdBlockingConditionalUseCase.kt:19-39` |
| Category | Authentication / instance isolation |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Any request to a non-active instance; "Multi-status Change" |
| Current behaviour | On a 401 the authenticator logs in to whichever connection is active, puts that session id on the original request and sends it to the other host. There is no attempt limit, so OkHttp repeats it until its own 21-request cap. |
| Expected behaviour | Renewal uses the connection the request was made for, happens once per expired session, is shared by concurrent requests, and gives up after one failed retry. |
| Root cause | `authenticate()` calls `connectionRepository.fetchActive()` and never inspects the request. The in-progress flag is a non-atomic check-then-set with a 300 ms wait. |
| Evidence | End to end with two disposable Pi-holes and "Multi-status Change" on: ended the idle instance's session, tapped Disable → 5 minutes. Neither instance was disabled, no message appeared, and the active instance went from 1 to 15 app sessions, after which a new login returned `429 api_seats_exceeded`. Probe: one 401 produced 21 logins and 21 requests carrying the other instance's SID. Five concurrent 401s: 2-4 logins and 1-3 requests failing with 401. |
| User impact | Sessions expire after 30 minutes idle and only the active instance is polled, so with multi-status on this is the normal state of a second Pi-hole. The user is locked out of the web interface until sessions expire. A valid session id is disclosed to another host. |
| Maintenance impact | Any future multi-instance feature inherits the fault. |
| Recommended solution | Tag each request with its connection id; resolve that connection in the authenticator; guard renewal with a per-connection `Mutex`; stop when `response.priorResponse != null`; persist only the SID (see PHC-023). |
| Alternatives | Move renewal out of OkHttp into one suspend `withSession(connection) { }` wrapper in the data layer; simpler to test and removes `runBlocking`. |
| Complexity | M |
| Regression tests | MockWebServer with two hosts: SID never crosses hosts; N concurrent 401s cause one login; persistent 401 causes one login and an error. |
| Dependencies | None |
| Acceptance criteria | Session count on each test Pi-hole never exceeds 1 per app install during the journey above. |
| Roadmap phase | PA-1 |

<a id="phc-003"></a>
## PHC-003 (P0): Release builds write the Pi-hole password and session ids to the system log

| Field | Detail |
|---|---|
| Files | `…/PiHoleControlApplication.kt:14`<br>`…/di/NetworkModule.kt:79-88,209-217` |
| Category | Security / logging |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | All (every request) |
| Current behaviour | The release APK logs full request and response bodies and headers, including the login password in clear text. |
| Expected behaviour | No request logging in release; `sid`, `Authorization` and passwords redacted in debug. |
| Root cause | `Timber.DebugTree` is planted unconditionally, Ktor `Logging` is at `LogLevel.ALL`, and two OkHttp interceptors log headers. |
| Evidence | Installed the non-debuggable release APK, added a connection, read logcat: one line contained `"password": "<value>"` and 22 lines contained a session id. |
| User impact | Other apps cannot normally read logcat, but bug reports, adb and some vendor log collectors can. Users of a public app will paste logs into issues. DNS history is logged too. |
| Maintenance impact | Heavy logging also costs time on every response. |
| Recommended solution | Plant `DebugTree` only when `BuildConfig.DEBUG`; install the logging plugins only in debug, with `sanitizeHeader` and level HEADERS. |
| Alternatives | Remove HTTP logging entirely and use a proxy when needed. |
| Complexity | S |
| Regression tests | Unit test that the release client configuration has no logging plugin; CI step that greps release logcat in the instrumented job for the test password. |
| Dependencies | Enable `buildConfig` generation |
| Acceptance criteria | The same journey on a release build yields zero matches for password, SID and queried domains. |
| Roadmap phase | PA-1 |

<a id="phc-004"></a>
## PHC-004 (P1): Regex rules containing "+" are edited or deleted under the wrong name

| Field | Detail |
|---|---|
| Files | `…/data/api/FilterRulesApiServiceImpl.kt:69,86`<br>`…/data/api/LocalDnsApiServiceImpl.kt:36,49` |
| Category | API integration / data corruption |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Filters → edit / delete |
| Current behaviour | `encodeURLPath()` leaves `+` as is and FTL decodes it as a space. Deleting `^ad[0-9]+\.x` asks for `^ad[0-9] \.x`. Editing it creates that second rule and leaves the original unchanged, while the app reports success. |
| Expected behaviour | The exact rule is addressed. |
| Root cause | Path-style encoding where the server applies form-style decoding. |
| Evidence | Ktor output captured in a probe; the same URL sent to FTL v6.9: DELETE → 404, PUT → 200 with a new, different rule. In the app, deleting the `+` rule removed the corrupted twin and showed "Filter rule removed". `%2B` works. (A `/` in a regex works; that hypothesis was disproved.) |
| User impact | `+` is common in blocking regexes. Disabling such a rule appears to work but does not. |
| Maintenance impact | Low. |
| Recommended solution | Encode the segment with `encodeURLParameter()` or `encodeURLPathPart()` plus `%2B`, in one shared helper. |
| Alternatives | Use `POST /domains:batchDelete` for deletes. |
| Complexity | S |
| Regression tests | Parameterised test over `+ / ? # % space` asserting the encoded path; contract test against a disposable Pi-hole. |
| Dependencies | None |
| Acceptance criteria | Edit, disable and delete round-trip for each character. |
| Roadmap phase | PA-1 |

<a id="phc-005"></a>
## PHC-005 (P1): The Disable dialog can disable blocking indefinitely or for the wrong time

| Field | Detail |
|---|---|
| Files | `…/presentation/app/view/components/dialog/DisableStatusDialog.kt:56,99-113,136-149`<br>`…/data/api/StatusApiServiceImpl.kt:60-66` |
| Category | Destructive action |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Disable dialog (all screens) |
| Current behaviour | Confirm is enabled with nothing selected and sends a timer of 0, which Pi-hole treats as no timer. A custom time typed earlier still wins after a preset is chosen. |
| Expected behaviour | Confirm is disabled until a valid choice exists, and the highlighted choice is what is sent. |
| Root cause | The dialog tracks a preset, a sentinel (`Long.MIN_VALUE`) and two text fields separately and lets the text fields win. |
| Evidence | Open → Confirm: server reported `disabled, timer null`. Typed 3 h, then picked 30 seconds (highlighted): server timer was 10,796 s. Screenshot `evidence/disable-30s-applies-3h.png`. |
| User impact | The whole network loses protection without the user knowing. |
| Maintenance impact | Sentinels leak into the API layer. |
| Recommended solution | One sealed `DisableDuration` state (Preset, Indefinite, Custom), Confirm enabled only when valid, reject non-positive timers in the repository. |
| Alternatives | Apply presets on tap with no Confirm. |
| Complexity | S |
| Regression tests | Dialog state tests for each path; repository test that 0 or negative never reaches the API. |
| Dependencies | None |
| Acceptance criteria | Server timer equals the highlighted choice in every case. |
| Roadmap phase | PA-1 |

<a id="phc-006"></a>
## PHC-006 (P1): One unusual DNS query makes the whole query log unusable

| Field | Detail |
|---|---|
| Files | `…/data/model/responses/PiHoleLogsResponseData.kt`<br>`…/domain/model/PiHoleLogsEntity.kt:43,59,86,110`<br>`…/data/mappers/LogEntryMapper.kt` |
| Category | API integration / resilience |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Logs |
| Current behaviour | Query type, status, reply and DNSSEC are closed enums that throw on unknown values, so one row fails the whole response. The data-layer value `NONE` also has no domain counterpart. |
| Expected behaviour | Unknown values are shown as raw text and every other row still loads. |
| Root cause | Strict parsing of a server-owned, growing vocabulary, duplicated in the data and domain layers. |
| Evidence | Sent one CAA lookup. FTL returned `"type":"TYPE257"` and the Logs screen became "No PiHoleLogEntryType found for value: TYPE257". Screenshot `evidence/logs-broken-by-caa-query.png`. |
| User impact | CAA lookups are routine (certificate issuance). Logs then fail until the row scrolls out of the requested window. Any new FTL status does the same. |
| Maintenance impact | Four enums and four serializers exist twice. |
| Recommended solution | Decode to a value class or an enum with an `Unknown(raw)` case; keep one definition. |
| Alternatives | `coerceInputValues` with defaults, which hides the raw value. |
| Complexity | M |
| Regression tests | Fixtures with TYPE257, unknown status, reply and DNSSEC values. |
| Dependencies | None |
| Acceptance criteria | A log with unknown values renders all rows. |
| Roadmap phase | PA-1 |

<a id="phc-007"></a>
## PHC-007 (P1): Automatic refresh stops for good after a single failure

| Field | Detail |
|---|---|
| Files | `…/domain/usecases/PeriodicRefreshUseCase.kt:48-73` |
| Category | State / polling |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Dashboard, Statistics, Filters, Logs, status shield |
| Current behaviour | After one failed poll the mode becomes Manual. A later successful manual refresh sets Automatic but schedules nothing. |
| Expected behaviour | Polling continues with back-off and resumes on success. |
| Root cause | Mutable refresh mode shared between flow restarts; the Manual branch never re-triggers. A custom interval (Live Logging, Filters) is also lost. |
| Evidence | Probe with virtual time: 5 s polling, one failure, then nothing for 10 minutes; a manual refresh gave one update, then nothing. On the emulator, pausing the Pi-hole for about 20 s left 0 requests in the 20 s after it recovered. |
| User impact | A brief Wi-Fi drop leaves stale or error content until the user acts. |
| Maintenance impact | The unit test named "transitions to automatic mode" never checks that polling resumes. |
| Recommended solution | Replace the mode variable with a loop: fetch, emit, delay (interval or back-off), restarted by connection, network and trigger changes. |
| Alternatives | `retryWhen` with back-off. |
| Complexity | M |
| Regression tests | Virtual-time tests: failure then recovery; interval preserved; manual refresh resets the timer. |
| Dependencies | None |
| Acceptance criteria | After an outage of any length, data is fresh within one back-off interval without interaction. |
| Roadmap phase | PA-1 |

<a id="phc-008"></a>
## PHC-008 (P1): An unreachable Pi-hole is shown as "blocking disabled"

| Field | Detail |
|---|---|
| Files | `…/presentation/app/viewmodel/AppViewModel.kt:54`<br>`…/presentation/app/view/PiHoleControlApp.kt:147-153` |
| Category | State / correctness |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | App bar (all screens) |
| Current behaviour | Any status other than ENABLED, including unknown, shows the red shield and offers "Enable ad-blocking?". |
| Expected behaviour | Separate looks for enabled, disabled (with time left), and unknown or unreachable. |
| Root cause | A five-value status is reduced to a Boolean. |
| Evidence | After an outage the shield stayed red while the server reported `enabled`, and tapping it offered Enable. With PHC-007 it stays wrong. Screenshot `evidence/shield-wrong-after-outage.png`. |
| User impact | The app's most important indicator is wrong when it matters. |
| Maintenance impact | `timer` is parsed but never shown. |
| Recommended solution | Carry a sealed status into the app bar and add the remaining time. |
| Alternatives | None worth considering. |
| Complexity | S |
| Regression tests | ViewModel tests for each status; screenshot tests for the three looks. |
| Dependencies | PHC-007 |
| Acceptance criteria | The shield is never red unless the server said disabled. |
| Roadmap phase | PA-1 |

<a id="phc-009"></a>
## PHC-009 (P1): "All connections" enable/disable stops at the first failure and reports nothing

| Field | Detail |
|---|---|
| Files | `…/domain/usecases/app/DisableAdBlockingConditionalUseCase.kt:24-39`<br>`…/domain/usecases/app/EnableAdBlockingConditionalUseCase.kt`<br>`…/presentation/app/viewmodel/AppViewModel.kt:146,158` |
| Category | Reliability / error handling |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Enable / Disable dialogs |
| Current behaviour | Instances are processed in order and the rest are skipped after a failure. `onFailure { }` discards the error. Connections pending deletion are included. |
| Expected behaviour | Every instance is attempted and the result is shown per instance. |
| Root cause | `fold` short-circuits; empty failure handlers. |
| Evidence | Probe with A, B (down), C: only A and B were attempted. On the emulator, failure showed no message at all. |
| User impact | Some Pi-holes stay in the old state and the user believes all changed. |
| Maintenance impact | Two near-identical use cases. |
| Recommended solution | Run in parallel with `supervisorScope`, return a list of results, show "2 of 3 updated; PiB: unreachable". Merge the two use cases. |
| Alternatives | Sequential without short-circuit. |
| Complexity | S |
| Regression tests | Mixed-result tests; UI test for the message. |
| Dependencies | PHC-002 |
| Acceptance criteria | Partial failure is always visible and never blocks other instances. |
| Roadmap phase | PA-1 |

<a id="phc-010"></a>
## PHC-010 (P1): Time labels on the "Queries over the last 24 hours" chart are wrong

| Field | Detail |
|---|---|
| Files | `…/data/mappers/QueriesOverTimeMapper.kt:10,13`<br>`…/domain/model/OverTimeEntity.kt:8-11` |
| Category | Data visualisation |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Dashboard |
| Current behaviour | Axis labels are unrelated to the time of the data. |
| Expected behaviour | Both dashboard charts show the same, correct, local times. |
| Root cause | The mapper stores milliseconds; `OverTimeEntity.time` reads them as seconds. |
| Evidence | Probe: 07:45 was labelled 22:00, and each hour moved the label by 16 hours. On screen the 24-hour chart read 11:20, 03:20, 19:20, 11:20, 03:20 (8-hour steps the wrong way round), while the clients chart below read 12:25 PM, 4:25 PM for the same period. Screenshot of the first chart: `evidence/dashboard-axis-labels.png`. `QueriesOverTimeMapperTest` asserts the millisecond value, so it locks the bug in. |
| User impact | The user cannot tell when a spike happened. |
| Maintenance impact | No unit in the property name. |
| Recommended solution | Store an `Instant` (or `epochSeconds`) and format in one place, honouring the 12/24-hour setting. |
| Alternatives | Use `ofEpochMilli`. |
| Complexity | S |
| Regression tests | Label test in two time zones and across a DST change. |
| Dependencies | None |
| Acceptance criteria | Both charts agree with the server timestamps. |
| Roadmap phase | PA-1 |

<a id="phc-011"></a>
## PHC-011 (P1): Bottom navigation hides on screens that do not scroll, and can disappear completely

| Field | Detail |
|---|---|
| Files | `…/presentation/app/view/PiHoleControlApp.kt:92-114,172-180,194-211,227-229`<br>`…/presentation/navigation/graphs/MainNavigationGraph.kt` |
| Category | Navigation / layout |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Statistics, Dashboard, Tools, Local DNS, all tabs |
| Current behaviour | Swiping up hides the bar even when all content is visible. The offset is shared by all destinations and is not reset on navigation. |
| Expected behaviour | See the behaviour table in 05-ui-ux-audit.md section 3. |
| Root cause | `onPreScroll` adds the *available* delta, that is finger movement, before any child has consumed it, and returns zero. Non-scrollable `verticalScroll` and lazy containers still dispatch it. Bottom padding is derived from the same offset, so the viewport resizes while scrolling. |
| Evidence | Statistics → Clients with both cards fully visible: bar gone after one swipe (`evidence/bottom-nav-hidden-clients.png`). Swipe in Local DNS, then go back to Tools: no bar, and swiping down does not bring it back because Tools has nothing scrollable (`evidence/bottom-nav-stranded-tools.png`). The bar only returns after visiting a scrollable screen or restarting. |
| User impact | Primary navigation vanishes for no visible reason. From Tools the only way out is through Local DNS, Settings or a restart. |
| Maintenance impact | Hand-written scroll logic in the app shell, plus a debug log per scroll event. |
| Recommended solution | Remove the custom connection and keep the bar always visible (preferred: five destinations, short screens). If hiding is wanted, use Material `BottomAppBarDefaults.exitAlwaysScrollBehavior`, driven by consumed scroll, and reset it on each destination change. |
| Alternatives | Switch to `onPostScroll` with the consumed delta; still needs the padding and reset fixes. |
| Complexity | S |
| Regression tests | Compose tests for the behaviour table; at minimum short content, Local DNS → Tools, tab change, rotation. |
| Dependencies | Decide: always visible or hide on scroll |
| Acceptance criteria | All rows of the table pass on phone, landscape and 200% font. |
| Roadmap phase | PA-4 |

<a id="phc-012"></a>
## PHC-012 (P1): The refresh interval dialog crashes on empty input and accepts 0

| Field | Detail |
|---|---|
| Files | `…/presentation/settings/view/components/dialogs/RefreshIntervalDialog.kt:92` |
| Category | Input validation / stability |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Settings → Data Refresh Interval |
| Current behaviour | Empty input throws `NumberFormatException`. 0 is saved and used as the delay. |
| Expected behaviour | Only 1 s or more can be confirmed. |
| Root cause | `text.toLong()` with no validation in the UI or repository. |
| Evidence | Empty + Confirm: crash in logcat. With 0: 75.7 requests per second and 146% CPU, against 0.8 requests per second at 5 s. It survives restart. Polling did stop in the background. |
| User impact | Crash, battery drain, and load on a Raspberry Pi. |
| Maintenance impact | Low. |
| Recommended solution | `toLongOrNull()`, disable Confirm when invalid, clamp to 1-3600 s in the repository. Allow more than 60 s. |
| Alternatives | Fixed choices (5, 10, 30, 60 s, off). |
| Complexity | S |
| Regression tests | Dialog and repository boundary tests: empty, 0, 1, maximum. |
| Dependencies | None |
| Acceptance criteria | No input can crash or produce an interval under 1 s. |
| Roadmap phase | PA-1 |

<a id="phc-013"></a>
## PHC-013 (P1): The connection form crashes on an empty port and rejects valid hosts

| Field | Detail |
|---|---|
| Files | `…/presentation/connections/modify/ModifyConnectionsContract.kt:35`<br>`…/presentation/connections/modify/viewmodel/ModifyConnectionViewModel.kt:171-225`<br>`…/utils/extensions/StringExt.kt:3-10`<br>`app/src/main/res/values/strings.xml:308,310` |
| Category | Input validation / stability |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Setup and edit connection |
| Current behaviour | Save with an empty port crashes. IPv4 addresses ending .250-.255, single-label names and IPv6 are flagged invalid. The message is literally "%s is not a valid host". Errors do not disable Save. |
| Expected behaviour | Valid hosts are accepted, errors read correctly, and Save is blocked while errors exist. |
| Root cause | `port.toInt()`; a line break and an extra `\|` inside the IPv4 regex; unformatted string resources. |
| Evidence | Crash reproduced (`NumberFormatException: ""`). Probe: 192.168.1.249 valid, .250 and .255 invalid, `raspberrypi`, `fe80::1` and `[fd00::53]` invalid. Screenshot `evidence/host-validation.png`. |
| User impact | First-run failure for ordinary set-ups. |
| Maintenance impact | Tests cover no address above .1. |
| Recommended solution | Validate by parsing (OkHttp `HttpUrl` builder), `toIntOrNull`, format the strings, disable Save on error. |
| Alternatives | Fix the regex only. |
| Complexity | S |
| Regression tests | Table test of hosts; ViewModel test that Save with errors does nothing. |
| Dependencies | None |
| Acceptance criteria | All hosts in the table behave as listed; no crash. |
| Roadmap phase | PA-1 |

<a id="phc-014"></a>
## PHC-014 (P1): A rule can be saved with no group, so it applies to nobody

| Field | Detail |
|---|---|
| Files | `…/presentation/filters/viewmodel/FiltersViewModel.kt:144-162,313-324` |
| Category | Correctness |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Filters → Add rule |
| Current behaviour | Deselecting the group, or a failed group fetch, sends `groups: []`. Pi-hole stores the rule but applies it to no client. The app says "Filter rule added". |
| Expected behaviour | At least one group, defaulting to group 0; a failed fetch is reported. |
| Root cause | Failure is mapped to an empty list. A unit test asserts that behaviour. |
| Evidence | Added `grouptest.example` with no group: success toast, server shows `groups: []`. |
| User impact | The user believes a domain is blocked when it is not. |
| Maintenance impact | Test cements the fault. |
| Recommended solution | Disable Add with no group, fall back to group 0 or show an error when groups cannot load. |
| Alternatives | Warn but allow. |
| Complexity | S |
| Regression tests | ViewModel tests for both paths; replace the current test. |
| Dependencies | PHC-030 |
| Acceptance criteria | The app cannot create a rule with an empty group list by accident. |
| Roadmap phase | PA-1 |

<a id="phc-015"></a>
## PHC-015 (P1): Offline, a newly selected instance shows the previous instance's data

| Field | Detail |
|---|---|
| Files | `…/domain/usecases/PeriodicRefreshUseCase.kt:26,75-82` |
| Category | State / instance isolation |
| Verification status | Reproduced defect |
| Confidence | Medium |
| Screens | Dashboard, Statistics, Filters, Logs |
| Current behaviour | The cached last result has no owner. With no network, switching from A to B re-emits A's data under B's name. |
| Expected behaviour | Cached data is keyed by connection and marked stale. |
| Root cause | Unkeyed `lastResult`, also behind an unchecked cast. |
| Evidence | Probe: `active=B shows=data-of-A`. Also by inspection: while online, screens keep A's data until B's first response. Not reproduced through the UI. |
| User impact | Decisions are made on the wrong server's data. |
| Maintenance impact | Hidden coupling. |
| Recommended solution | Key the cache by connection id and emit Loading on change. Include the connection id in screen state. |
| Alternatives | Clear the cache on change. |
| Complexity | S |
| Regression tests | Switch tests online and offline. |
| Dependencies | PHC-007 |
| Acceptance criteria | No emission ever pairs one connection with another's data. |
| Roadmap phase | PA-1 |

<a id="phc-016"></a>
## PHC-016 (P1): Pi-hole and proxy passwords are stored in clear text

| Field | Detail |
|---|---|
| Files | `app/src/main/sqldelight/eu/wedgess/piholecontrol/Connection.sq`<br>`…/di/DatabaseModule.kt:23-37` |
| Category | Security / storage |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Connections |
| Current behaviour | `Password`, `AuthPassword` and `Sid` are plain columns in `piholecontrol.db`. |
| Expected behaviour | Encrypted with a key held in Android Keystore. |
| Root cause | No secret storage layer. |
| Evidence | Read back from the debug build's database. |
| User impact | Exposed on rooted devices, through physical extraction, or any future backup or export feature. App sandboxing and `allowBackup=false` limit this today, but the data extraction rules are the untouched template, and on Android 12+ `allowBackup=false` does not stop device-to-device transfer on every manufacturer's phones (not tested). |
| Maintenance impact | No migrations exist yet; this needs the first one. |
| Recommended solution | AES-GCM key in Keystore; encrypt the three columns; migrate on first start. Exclude the database from device transfer. Leave the rest of the database alone. |
| Alternatives | SQLCipher (heavier, not needed). |
| Complexity | M |
| Regression tests | Migration test from the current schema; database bytes contain no known password. |
| Dependencies | First `.sqm` migration |
| Acceptance criteria | A raw dump contains no credential. |
| Roadmap phase | PA-1 |

<a id="phc-017"></a>
## PHC-017 (P1): "Trust all certificates" removes all protection from HTTPS

| Field | Detail |
|---|---|
| Files | `…/data/utils/AllCertsTrustManager.kt`<br>`…/di/NetworkModule.kt:113-143,165-196` |
| Category | Security / TLS |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Connection → advanced |
| Current behaviour | The option accepts any certificate for any host, permanently. Pi-hole's default certificate is self-signed, so users must choose this or HTTP. |
| Expected behaviour | The user approves one certificate, which is then pinned for that connection; a change is reported. |
| Root cause | Only two choices exist: system trust or none. |
| Evidence | Inspection only. No interception was attempted. |
| User impact | Anyone on the path can take the admin password. |
| Maintenance impact | Four HTTP clients exist because of this flag (PHC-044). |
| Recommended solution | Trust on first use: show the SHA-256 fingerprint, store it per connection, and compare it in a custom trust manager. Show a warning for the old setting and migrate users. |
| Alternatives | Let users import the Pi-hole CA through a network security config that allows user CAs. |
| Complexity | M |
| Regression tests | TLS tests: pinned accepted, changed rejected, valid public certificate accepted. |
| Dependencies | PHC-016 (schema migration) |
| Acceptance criteria | No code path accepts an unapproved certificate. |
| Roadmap phase | PA-1 |

<a id="phc-018"></a>
## PHC-018 (P1): The coverage report measures 135 lines, so coverage is unknown to CI

| Field | Detail |
|---|---|
| Files | `build-logic/convention/src/main/kotlin/eu/wedgess/jacoco`<br>`.codecov/codecov.yml`<br>`.github/workflows/ci.yml` |
| Category | Build / quality gate |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | None |
| Current behaviour | `jacocoTestDebugUnitTestReport` succeeds but contains only generated Java protobuf classes: 66 of 135 lines. |
| Expected behaviour | The report covers the Kotlin code. |
| Root cause | AGP 9 compiles Kotlin into `intermediates/built_in_kotlinc`; the task reads the old `tmp/kotlin-classes`. |
| Evidence | Read the generated XML, then rebuilt the report from the same `.exec` file and the right classes: 69.9% line and 54.8% branch with the project's exclusions, 31.6% and 25.2% for all code. |
| User impact | None direct. |
| Maintenance impact | Regressions are invisible. The exclusions also hide all UI code. |
| Recommended solution | Take classes from AGP's `ScopedArtifact.CLASSES`, fail if the class count is under a floor, then decide on Kover. |
| Alternatives | Move to Kover, subject to a compatibility check with AGP 9. |
| Complexity | S |
| Regression tests | CI assertion that the report contains `PeriodicRefreshUseCase`. |
| Dependencies | Approval to change build files |
| Acceptance criteria | CI reports the figures above (±1%). |
| Roadmap phase | PA-0 |

<a id="phc-019"></a>
## PHC-019 (P2): Back does not go back: Settings and tabs intercept it, and tabs stack up

| Field | Detail |
|---|---|
| Files | `…/presentation/settings/navigation/SettingsRoot.kt:57`<br>`…/presentation/app/view/PiHoleControlApp.kt:184-188`<br>`…/presentation/navigation/bottom/BottomNavigationBar.kt:29` |
| Category | Navigation |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Settings, all tabs |
| Current behaviour | System Back on Settings shows "press again to exit" instead of returning. Each tab tap pushes a new entry; the "already here" check compares unrelated types and never matches. |
| Expected behaviour | Back leaves Settings; Back on a tab goes to Home, then exits; tabs keep their state. |
| Root cause | `DoublePressToExitBackHandler` on a child screen; `navigate()` without `launchSingleTop`, `popUpTo` or `restoreState`. |
| Evidence | Back on Settings and on Statistics stayed on the same screen. Entry stacking is by inspection. |
| User impact | Unexpected exits; filters, search and scroll position are lost on every tab change; no predictive back. |
| Maintenance impact | Every visit creates new ViewModels. |
| Recommended solution | Standard bottom-navigation options; remove the handler from Settings and preferably everywhere. |
| Alternatives | Keep double-press on Home only. |
| Complexity | S |
| Regression tests | Navigation tests for back and state restore. |
| Dependencies | PHC-011 |
| Acceptance criteria | Back stack depth never exceeds 2 for tabs. |
| Roadmap phase | PA-2 |

<a id="phc-020"></a>
## PHC-020 (P2): Rotation discards unsaved connection edits; process death loses all form and filter state

| Field | Detail |
|---|---|
| Files | `…/presentation/connections/modify/navigation/ModifyConnectionRoot.kt:31-41`<br>`…/presentation/connections/modify/viewmodel/ModifyConnectionViewModel.kt:349-372` |
| Category | State |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Edit connection; Filters; Logs |
| Current behaviour | The screen reloads the saved connection each time it enters composition. |
| Expected behaviour | Edits survive rotation and process death. |
| Root cause | `LaunchedEffect(Unit)` sends `FetchCurrentConnection`; nothing uses `SavedStateHandle` for input. |
| Evidence | Changed the name, rotated: the old name came back. Process death is by inspection. |
| User impact | Lost input. |
| Maintenance impact | `fetchConnection()` also uses `getOrThrow()` in a coroutine, so a missing row would crash. |
| Recommended solution | Load once in `init`; keep drafts in `SavedStateHandle`, but never the password. |
| Alternatives | `rememberSaveable` in the form. |
| Complexity | S |
| Regression tests | ViewModel recreation test; `StateRestorationTester`. |
| Dependencies | None |
| Acceptance criteria | Edits survive both events. |
| Roadmap phase | PA-2 |

<a id="phc-021"></a>
## PHC-021 (P2): The Basic Auth realm field edits the username

| Field | Detail |
|---|---|
| Files | `…/presentation/connections/modify/view/components/ModifyConnectionAdvancedSettings.kt:75` |
| Category | Correctness |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Connection → advanced |
| Current behaviour | Typing in Realm sends `OnAuthUsernameChanged`. The realm stays empty and the username is overwritten. |
| Expected behaviour | Each field edits itself. |
| Root cause | Copy and paste. |
| Evidence | On the emulator, typing in Realm left it empty and replaced the username. |
| User impact | Proxy login breaks. |
| Maintenance impact | None. |
| Recommended solution | Send `OnAuthRealmChanged`. Consider removing the field: with preemptive Basic auth the realm has no visible effect. |
| Alternatives | Remove realm entirely. |
| Complexity | S |
| Regression tests | Compose test typing in each field. |
| Dependencies | None |
| Acceptance criteria | Fields are independent. |
| Roadmap phase | PA-1 |

<a id="phc-022"></a>
## PHC-022 (P2): Error handling exposes raw exceptions and replaces good data

| Field | Detail |
|---|---|
| Files | `…/data/utils/HttpClientExt.kt:33-52`<br>`…/presentation/logs/viewmodel/LogsViewModel.kt:95-105`<br>`…/presentation/dashboard/viewmodel/DashboardViewModel.kt` |
| Category | Error handling |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | All data screens |
| Current behaviour | One failed poll replaces loaded content with a full-screen error such as "java.lang.Exception: Network error occurred: Socket timeout has expired [url=…]". Failed adds and edits close the dialog and drop the input and Pi-hole's hint. |
| Expected behaviour | Keep the last data with a "not updated since" note; plain messages; dialogs stay open on failure. |
| Root cause | Errors are strings wrapped in `Exception`; one result type for both first load and refresh. |
| Evidence | Outage test; `evidence/logs-broken-by-caa-query.png`. The invalid-regex hint ("Missing ']'") returned by the API is discarded (inspection). |
| User impact | Users cannot tell what to do. |
| Maintenance impact | No typed errors to branch on; the code checks `contains("password incorrect")`. |
| Recommended solution | A small sealed `PiHoleError` (Unreachable, Timeout, Unauthorised, SeatsExceeded, Tls, Api(message, hint), Parse); add `isStale` and `lastUpdated` to loaded state. Set explicit timeouts. |
| Alternatives | Map to strings in the UI only. |
| Complexity | M |
| Regression tests | Mapping tests per error; state test that refresh failure keeps data. |
| Dependencies | PHC-007 |
| Acceptance criteria | No exception class name or URL is ever shown. |
| Roadmap phase | PA-2 |

<a id="phc-023"></a>
## PHC-023 (P2): Editing a connection is unchecked, clears the session and can be overwritten

| Field | Detail |
|---|---|
| Files | `…/presentation/connections/modify/viewmodel/ModifyConnectionViewModel.kt:227-248,323-343`<br>`…/data/network/SessionIdAuthenticator.kt:49-51`<br>`…/data/repository/ConnectionRepositoryImpl.kt:54-61` |
| Category | Data integrity |
| Verification status | Confirmed defect |
| Confidence | Medium |
| Screens | Edit connection |
| Current behaviour | Saving an edit skips validation and writes an empty SID. Session renewal writes the whole row back from an earlier read, so a concurrent edit can be lost. |
| Expected behaviour | An edit is tested before saving. Renewal updates only the SID. |
| Root cause | Read-modify-write of the full row from two places. |
| Evidence | Inspection. The race was not reproduced. |
| User impact | Wrong passwords are discovered later as vague errors. |
| Maintenance impact | One update query for all purposes. |
| Recommended solution | Add `updateSid(id, sid)`; use the same validate-then-save path as Add, with "save anyway". |
| Alternatives | Transaction with version column. |
| Complexity | S |
| Regression tests | Repository test interleaving edit and renewal. |
| Dependencies | PHC-002 |
| Acceptance criteria | A renewal never changes any column but Sid. |
| Roadmap phase | PA-1 |

<a id="phc-024"></a>
## PHC-024 (P2): Logs re-query on every keystroke and on unrelated sheet changes

| Field | Detail |
|---|---|
| Files | `…/presentation/logs/viewmodel/LogsViewModel.kt:57-113,115-130` |
| Category | Performance / networking |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Logs |
| Current behaviour | Search has no debounce. Opening the filter sheet, expanding a section or receiving suggestions restarts the fetch. A suggestions collector is added on each re-subscription and never cancelled. |
| Expected behaviour | One query 300 ms after typing stops; sheet visibility does not touch the network. |
| Root cause | Visibility flags and query parameters share one state flow. |
| Evidence | Typing "github.com" caused 6 searches; opening the sheet caused 3 log requests. The collector leak is by inspection. |
| User impact | Load on the Pi-hole and flicker. |
| Maintenance impact | Hard to reason about. |
| Recommended solution | Split `LogQuery` from sheet UI state; `debounce`, `distinctUntilChanged`; collect suggestions inside the state flow. |
| Alternatives | Search on submit only. |
| Complexity | M |
| Regression tests | Virtual-time test counting requests. |
| Dependencies | None |
| Acceptance criteria | Ten keystrokes cause one request. |
| Roadmap phase | PA-2 |

<a id="phc-025"></a>
## PHC-025 (P2): Logs load only the newest rows and filter status after the limit

| Field | Detail |
|---|---|
| Files | `…/data/repository/LogsRepositoryImpl.kt:54-60`<br>`…/data/api/LogsApiServiceImpl.kt:33-42`<br>`…/presentation/logs/model/LogEntryStatus.kt` |
| Category | Feature / correctness |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Logs |
| Current behaviour | No paging. "Blocked" filters the newest N rows on the device, so it can show few or none. "Blocked" also includes UNKNOWN. |
| Expected behaviour | Paging by cursor; status filtered on the server. |
| Root cause | `cursor`, `start` and `recordsFiltered` are ignored. |
| Evidence | Inspection, plus API responses showing `cursor` and `recordsFiltered`. |
| User impact | Older blocked queries cannot be found. |
| Maintenance impact | None. |
| Recommended solution | Use `cursor` + `start`/`length` with a simple append list and pass `status` where the API supports it. |
| Alternatives | AndroidX Paging (only if the simple list proves insufficient). |
| Complexity | M |
| Regression tests | Repository test for paging and for sparse blocked rows. |
| Dependencies | PHC-006, PHC-024 |
| Acceptance criteria | Any record the web UI can reach is reachable. |
| Roadmap phase | PA-5 |

<a id="phc-026"></a>
## PHC-026 (P2): Filter, search and date controls depend on the log having loaded

| Field | Detail |
|---|---|
| Files | `…/presentation/logs/navigation/LogsRoot.kt:60-95`<br>`…/presentation/logs/view/LogsScreen.kt` |
| Category | UI state |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Logs |
| Current behaviour | App-bar actions are installed only once data has loaded, and the pickers are drawn only inside the loaded content. After a filter returns nothing, the time picker does not open. |
| Expected behaviour | Controls work in every state; empty results offer "Clear filters". |
| Root cause | Controls nested in the Loaded branch. |
| Evidence | Inspection. |
| User impact | Dead ends when the first load fails or a filter matches nothing. |
| Maintenance impact | State spread over three flows. |
| Recommended solution | Lift actions and dialogs above the result switch. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | UI test from Empty and Error. |
| Dependencies | None |
| Acceptance criteria | Every control works in all four states. |
| Roadmap phase | PA-2 |

<a id="phc-027"></a>
## PHC-027 (P2): Top-list percentages are shares of the list, not of all queries

| Field | Detail |
|---|---|
| Files | `…/data/model/responses/PiHoleTopQueriesCombinedResponseData.kt:24-32`<br>`…/data/model/responses/PiHoleTopClientsCombinedResponseData.kt:24` |
| Category | Data visualisation |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Statistics → Domains, Clients |
| Current behaviour | The denominator is the sum of the returned rows. |
| Expected behaviour | Use `total_queries` and `blocked_queries`, which the API returns. |
| Root cause | `sumOf { count }`; API totals ignored. |
| Evidence | Inspection. Example from the test server: 55 requests to wikipedia.org were shown as 31.25%, that is 55 of the 176 requests in the list, not of all queries. Format also varies ("99.0 %", "0.99 %", "31.02%"). |
| User impact | Overstated shares. |
| Maintenance impact | Tests assert the current maths. |
| Recommended solution | Use the API totals; one percentage formatter. |
| Alternatives | Label the column "share of top 10". |
| Complexity | S |
| Regression tests | Mapper test with totals larger than the list. |
| Dependencies | None |
| Acceptance criteria | Figures match the web UI. |
| Roadmap phase | PA-1 |

<a id="phc-028"></a>
## PHC-028 (P2): Edits and bulk deletes can half-finish

| Field | Detail |
|---|---|
| Files | `…/data/repository/FilterRulesRepositoryImpl.kt:98-126`<br>`…/data/repository/LocalDnsRepositoryImpl.kt:67-84`<br>`…/presentation/filters/viewmodel/FiltersViewModel.kt:291-310`<br>`…/presentation/localdns/viewmodel/LocalDnsViewModel.kt:248-263` |
| Category | Data integrity |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Filters, Local DNS |
| Current behaviour | Changing a rule's type or a DNS record adds the new item, then deletes the old one. If the delete fails both remain and the message says only "failed". Bulk deletes run one by one, and after a partial failure the selection still holds removed items. |
| Expected behaviour | Clear partial results, list refreshed, selection reduced to what remains. |
| Root cause | Several calls treated as one. |
| Evidence | Inspection. |
| User impact | Duplicate or contradictory rules. |
| Maintenance impact | Duplicated in two features. |
| Recommended solution | Use `POST /domains:batchDelete`. For replacements report "added, old one not removed" and refresh. PUT can change a rule's type in place; verify against the API first. |
| Alternatives | Compensating delete of the new item. |
| Complexity | M |
| Regression tests | Fault-injection tests per step. |
| Dependencies | PHC-004 |
| Acceptance criteria | After any failure the screen equals the server. |
| Roadmap phase | PA-1 |

<a id="phc-029"></a>
## PHC-029 (P2): Changes are not tied to the instance they were chosen on

| Field | Detail |
|---|---|
| Files | `…/domain/usecases/filters/RemoveFilterRuleUseCase.kt:19`<br>`…/domain/usecases/filters/AddFilterRuleUseCase.kt`<br>`…/presentation/localdns/viewmodel/LocalDnsViewModel.kt` |
| Category | Architecture / instance isolation |
| Verification status | Potential risk |
| Confidence | Medium |
| Screens | Filters, Local DNS, Diagnosis |
| Current behaviour | Every change looks up the active connection when it runs, not when the item was shown. |
| Expected behaviour | The item carries its connection id. |
| Root cause | `fetchActive()` inside each use case. |
| Evidence | Tested: selection mode and dialogs hide the instance switcher, so deleting on the wrong instance was **not** reachable through the UI. |
| User impact | None today. |
| Maintenance impact | One UI change (for example an instance switcher that stays visible) would make it a P0. |
| Recommended solution | Pass the connection id from screen state into the use case. |
| Alternatives | Clear selection on instance change. |
| Complexity | M |
| Regression tests | Test: active changes between display and confirm. |
| Dependencies | PHC-002, PHC-015 |
| Acceptance criteria | Use cases no longer read the active connection implicitly. |
| Roadmap phase | PA-2 |

<a id="phc-030"></a>
## PHC-030 (P2): Group requests cannot renew an expired session

| Field | Detail |
|---|---|
| Files | `…/data/api/GroupApiServiceImpl.kt:20-21,33-47`<br>`…/di/ServicesModule.kt:99-105` |
| Category | API integration |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Filters → add / edit |
| Current behaviour | The group service uses the login HTTP client, which has no renewal. `updateGroup` uses POST where the API expects PUT and does not encode the name. |
| Expected behaviour | Same client as every other call. |
| Root cause | Wrong qualifier. |
| Evidence | Inspection and the endpoint list of FTL v6.9. |
| User impact | Leads to PHC-014 when the session has expired. |
| Maintenance impact | Update and delete are unused code. |
| Recommended solution | Use the default client; delete the unused methods until group management exists. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Expired-session test for groups. |
| Dependencies | PHC-002 |
| Acceptance criteria | A 401 on groups renews once. |
| Roadmap phase | PA-1 |

<a id="phc-031"></a>
## PHC-031 (P2): Charts are hard to tell apart and silent to TalkBack

| Field | Detail |
|---|---|
| Files | `…/utils/ColorGenerator.kt:110-118`<br>`…/presentation/statistics/common/components/donutchart/DonutChart.kt`<br>`…/presentation/dashboard/model/LineChartInfo.kt:89` |
| Category | Accessibility / data visualisation |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Dashboard, Statistics |
| Current behaviour | Colours are hashed from names, so neighbours can be nearly identical. The donut is a bare Canvas with no semantics. Rounded axis values can repeat. |
| Expected behaviour | A fixed, checked palette in rank order; a text summary per chart. |
| Root cause | Hashing gives no separation. The HSL formula also has a precedence error (`lightness * (1 * saturation)`). |
| Evidence | "blocklist" and "one.one.one.one" had almost the same magenta; both client lines were blue. `evidence/statistics-colours.png`. |
| User impact | Unreadable for many people, not only colour-blind users. |
| Maintenance impact | Colour depends on data, not on design. |
| Recommended solution | Eight-colour categorical palette plus "Other"; `semantics { contentDescription }` with the top values; a table view already exists as the legend. |
| Alternatives | Fix the HSL formula only. |
| Complexity | M |
| Regression tests | Contrast test over the palette; semantics test. |
| Dependencies | None |
| Acceptance criteria | Adjacent series differ by at least 3:1 or are labelled directly. |
| Roadmap phase | PA-4 |

<a id="phc-032"></a>
## PHC-032 (P2): Key controls have no name for screen readers

| Field | Detail |
|---|---|
| Files | `…/presentation/common/components/CurrentConnectionStatus.kt:66`<br>`…/presentation/connections/list/view/ConnectionsScreen.kt:36`<br>`…/presentation/filters/view/FiltersScreen.kt`<br>`…/presentation/localdns/view/LocalDnsScreen.kt`<br>`…/presentation/common/components/SearchContent.kt`<br>`…/presentation/common/components/SwipeToDeleteItem.kt` |
| Category | Accessibility |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | All |
| Current behaviour | The shield, add buttons, expand arrows, clear search and dismiss controls are unlabelled. Checkbox labels are separate from their boxes. Row tiles carry duplicate names. |
| Expected behaviour | Every control announces a name, role and state. |
| Root cause | `contentDescription = ""` or `null` on interactive icons. |
| Evidence | UI tree dumps: the shield and the add button are clickable with empty text. TalkBack itself was not run. |
| User impact | The main action, disabling blocking, cannot be found by a blind user. |
| Maintenance impact | No accessibility tests. |
| Recommended solution | Name them ("Blocking enabled. Disable"); use `toggleable` rows; name the expand button that reveals Delete. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Accessibility checks in Compose tests. |
| Dependencies | PHC-008 |
| Acceptance criteria | No unnamed clickable node on any screen. |
| Roadmap phase | PA-4 |

<a id="phc-033"></a>
## PHC-033 (P2): Text on the summary cards and coloured labels is too faint

| Field | Detail |
|---|---|
| Files | `…/presentation/theme/Color.kt`<br>`…/presentation/dashboard/view/components` |
| Category | Accessibility |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Dashboard, Logs, Filters |
| Current behaviour | White on #00C0EF is 2.15:1, on #F39C12 2.19:1, on #00A65A 3.18:1, on #DD4B39 4.09:1. Labels use 80% white, giving 1.8 to 3.1:1. |
| Expected behaviour | 4.5:1 for text, 3:1 for large text and icons. |
| Root cause | Pi-hole v5 web colours used behind white text. |
| Evidence | Calculated from the source colours for the light theme; dark theme variants are darker and look better. |
| User impact | Hard to read in daylight. |
| Maintenance impact | None. |
| Recommended solution | Darken the four colours or use dark text; stop using alpha for text. |
| Alternatives | Neutral cards with a coloured icon. |
| Complexity | S |
| Regression tests | Contrast unit test for theme pairs. |
| Dependencies | None |
| Acceptance criteria | All text pairs pass WCAG AA. |
| Roadmap phase | PA-4 |

<a id="phc-034"></a>
## PHC-034 (P2): Large text and landscape make parts of the app unusable

| Field | Detail |
|---|---|
| Files | `…/presentation/settings/view/SettingsScreen.kt:34`<br>`…/presentation/tools/view/ToolsScreen.kt:20`<br>`…/presentation/app/view/components/dialog/DisableStatusDialog.kt:66`<br>`…/presentation/app/view/PiHoleControlApp.kt:172` |
| Category | Adaptive layout / accessibility |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Settings, Tools, dialogs, navigation |
| Current behaviour | In landscape, Settings shows only two items and does not scroll, so connections, interval and multi-status cannot be reached. At 200% text the navigation icon and label for Statistics are cut off and dialog buttons break inside words. |
| Expected behaviour | All content reachable at 200% text and in landscape. |
| Root cause | Fixed columns without scroll; navigation nested inside a fixed-height `BottomAppBar`. |
| Evidence | `evidence/settings-landscape.png`, `evidence/font-200.png`. |
| User impact | Blocks some users completely. |
| Maintenance impact | Three nested bars for one job. |
| Recommended solution | Add `verticalScroll`; make dialogs scroll; use `NavigationBar` alone. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Screenshot tests at 200% and landscape. |
| Dependencies | None |
| Acceptance criteria | Every setting reachable in both modes. |
| Roadmap phase | PA-4 |

<a id="phc-035"></a>
## PHC-035 (P2): No layout for tablets or foldables

| Field | Detail |
|---|---|
| Files | `…/presentation/app/view/PiHoleControlApp.kt` |
| Category | Adaptive layout |
| Verification status | Missing functionality |
| Confidence | High |
| Screens | All |
| Current behaviour | The phone layout is stretched. No navigation rail and no two-pane view. |
| Expected behaviour | Rail from 600 dp; dashboard in two columns; list and detail side by side. |
| Root cause | No window size handling. |
| Evidence | Tested at 1600×2560/320 dpi. No fold posture was tested. |
| User impact | Poor use of space, still usable. |
| Maintenance impact | None. |
| Recommended solution | `NavigationSuiteScaffold` and a two-column dashboard. Defer list-detail. |
| Alternatives | Leave as is for a phone-first app. |
| Complexity | M |
| Regression tests | Screenshot tests at 600 and 840 dp. |
| Dependencies | PHC-011 |
| Acceptance criteria | Rail shown at 600 dp and above. |
| Roadmap phase | PA-4 |

<a id="phc-036"></a>
## PHC-036 (P2): Dark mode is misdetected with dynamic colours

| Field | Detail |
|---|---|
| Files | `…/presentation/theme/Theme.kt:96` |
| Category | Design system |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Charts, labels |
| Current behaviour | `isDark` compares the text form of two colour schemes, so it is false for dynamic dark. |
| Expected behaviour | Follows the theme actually applied. |
| Root cause | String comparison instead of passing the flag. |
| Evidence | Inspection. Not checked on screen. |
| User impact | Light palette on a dark background. |
| Maintenance impact | Runs on every read. |
| Recommended solution | Provide `darkTheme` through a CompositionLocal. |
| Alternatives | `surface.luminance() < 0.5`. |
| Complexity | S |
| Regression tests | Theme test for all four combinations. |
| Dependencies | None |
| Acceptance criteria | Correct for all combinations. |
| Roadmap phase | PA-4 |

<a id="phc-037"></a>
## PHC-037 (P2): The log date filter can be a day off

| Field | Detail |
|---|---|
| Files | `…/presentation/logs/view/components/dialogs/LogsDatePickerDialog.kt:38-43` |
| Category | Correctness |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Logs → time filter |
| Current behaviour | The picker returns UTC midnight, which is converted with the local zone. |
| Expected behaviour | The chosen date is used. |
| Root cause | Wrong zone. |
| Evidence | Inspection. The test device was in UTC, where the fault cannot appear. |
| User impact | West of UTC the previous day is used. |
| Maintenance impact | None. |
| Recommended solution | Convert with `ZoneOffset.UTC`. Use the device 12/24-hour setting in the time picker. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Test with America/New_York. |
| Dependencies | None |
| Acceptance criteria | Chosen date equals filter date in every zone. |
| Roadmap phase | PA-1 |

<a id="phc-038"></a>
## PHC-038 (P2): Unused camera and barcode libraries make up about half the app

| Field | Detail |
|---|---|
| Files | `app/build.gradle.kts`<br>`app/src/main/AndroidManifest.xml`<br>`app/src/main/res/values/strings.xml:247-248` |
| Category | Dependencies / privacy |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | None |
| Current behaviour | ML Kit and CameraX are shipped and CAMERA is requested in the manifest, but no code uses them apart from six leftover `@ExperimentalGetImage` imports. `<uses-feature android.hardware.camera.any>` has no `required="false"`, so Google Play would hide the app from devices without a camera. |
| Expected behaviour | Not shipped. |
| Root cause | Left over from the Pi-hole v5 token scanner. |
| Evidence | Release APK is 42.3 MB; `libbarhopper_v3.so` for four ABIs is about 20 MB before models and code. The merged manifest contains Google DataTransport services and an ML Kit provider. |
| User impact | Larger download, a camera permission on a DNS app, and dormant Google telemetry components. |
| Maintenance impact | CameraX (`camera-view` → Media3) is also the only path to the outdated Guava (PHC-055). |
| Recommended solution | Remove both bundles, the permission, the annotations and the strings. |
| Alternatives | None; a scanner is not needed in v6. |
| Complexity | S |
| Regression tests | CI check on APK size and permissions. |
| Dependencies | Approval to remove dependencies |
| Acceptance criteria | APK under 25 MB before shrinking; CAMERA absent. |
| Roadmap phase | PA-1 |

<a id="phc-039"></a>
## PHC-039 (P2): Release build is not shrunk or optimised

| Field | Detail |
|---|---|
| Files | `app/build.gradle.kts`<br>`app/proguard-rules.pro` |
| Category | Performance / build |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | None |
| Current behaviour | `isMinifyEnabled = false`; no baseline profile. |
| Expected behaviour | R8 and resource shrinking on, with a tested keep list. |
| Root cause | Never configured. |
| Evidence | 65 MB of uncompressed dex. Median cold start 1.38 s on an emulator. |
| User impact | Slower start, bigger download. |
| Maintenance impact | The debug build differs less from release today; R8 needs its own test pass. |
| Recommended solution | Enable after PA-3 so release tests exist; add a baseline profile only if measured to help. |
| Alternatives | None. |
| Complexity | M |
| Regression tests | Smoke test on the release APK. |
| Dependencies | PHC-038, PA-3 |
| Acceptance criteria | Release smoke test passes; size recorded in CI. |
| Roadmap phase | PA-6 |

<a id="phc-040"></a>
## PHC-040 (P2): Sessions are never closed; two-factor login is not supported

| Field | Detail |
|---|---|
| Files | `…/data/api/AuthApiServiceImpl.kt`<br>`…/data/model/requests` |
| Category | API integration |
| Verification status | Missing functionality |
| Confidence | High |
| Screens | Connections |
| Current behaviour | No `DELETE /api/auth` when a connection is removed or replaced. Accounts with TOTP cannot log in. A wrong password and a full session table look alike. |
| Expected behaviour | Log out on delete; clear guidance for TOTP. |
| Root cause | Not built. |
| Evidence | Endpoint list; no TOTP field in the request. App passwords were not tested, and Pi-hole restricts them from changing settings unless allowed, which would affect Local DNS. |
| User impact | Sessions linger; users with 2FA are locked out. |
| Maintenance impact | None. |
| Recommended solution | Log out on delete and re-login. Recommend an app password for 2FA users and explain it in the form. |
| Alternatives | TOTP prompt (cannot renew unattended). |
| Complexity | M |
| Regression tests | Session-count contract test. |
| Dependencies | PHC-002 |
| Acceptance criteria | Deleting a connection leaves no session. |
| Roadmap phase | PA-5 |

<a id="phc-041"></a>
## PHC-041 (P2): Local DNS, Diagnosis and the permission screen have no tests

| Field | Detail |
|---|---|
| Files | `…/presentation/localdns/viewmodel/LocalDnsViewModel.kt`<br>`…/presentation/diagnosis/viewmodel/DiagnosisViewModel.kt`<br>`…/presentation/permissions/LocalNetworkPermissionGate.kt` |
| Category | Testing |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Local DNS, Diagnosis, permission |
| Current behaviour | 0 of 211, 0 of 142 and 0 of 78 lines covered in the two ViewModels and the permission gate. |
| Expected behaviour | Covered like Filters. |
| Root cause | Features added without tests; coverage was blind (PHC-018). |
| Evidence | Rebuilt coverage report. |
| User impact | Regressions reach users. |
| Maintenance impact | `FiltersViewModel` (60% line) and `FilterRulesRepositoryImpl` (48% line) are the next weakest. |
| Recommended solution | Add tests with the fixes that touch each area. |
| Alternatives | None. |
| Complexity | M |
| Regression tests | See 11-testing-and-coverage.md. |
| Dependencies | PHC-018 |
| Acceptance criteria | ViewModels at 90% line. |
| Roadmap phase | PA-3 |

<a id="phc-042"></a>
## PHC-042 (P2): No end-to-end, contract or screen tests

| Field | Detail |
|---|---|
| Files | `app/src/androidTest` |
| Category | Testing |
| Verification status | Missing functionality |
| Confidence | High |
| Screens | All |
| Current behaviour | Two instrumented tests exist, one a template, and CI runs neither. |
| Expected behaviour | The 16 critical journeys are automated against a mock server and a disposable Pi-hole. |
| Root cause | Not built. |
| Evidence | File listing and CI definition. Every P0 here passed 483 unit tests. |
| User impact | Defects found by hand. |
| Maintenance impact | Mocks agree with the code's assumptions, not with Pi-hole. |
| Recommended solution | Compose UI tests on the JVM with Robolectric first, then a nightly contract job with the Pi-hole container. |
| Alternatives | Emulator tests for everything (slow). |
| Complexity | L |
| Regression tests | Is itself the test work. |
| Dependencies | PA-1 for stable behaviour |
| Acceptance criteria | All journeys in document 11 run in CI. |
| Roadmap phase | PA-3 |

<a id="phc-043"></a>
## PHC-043 (P2): The domain layer depends on the presentation and data layers

| Field | Detail |
|---|---|
| Files | `…/domain/usecases/PeriodicRefreshUseCase.kt:8`<br>`…/domain/usecases/app/FetchAppInfoUseCase.kt`<br>`…/domain/usecases/logs/FetchLogsUseCase.kt`<br>`…/domain/usecases/statistics/FetchQueryTypesUseCase.kt`<br>`…/domain/usecases/statistics/FetchUpstreamDestinationsUseCase.kt`<br>`…/domain/repository/StatisticsRepository.kt` |
| Category | Architecture |
| Verification status | Architectural concern |
| Confidence | High |
| Screens | None |
| Current behaviour | Eight imports point outward: `RefreshFlow`, `LogEntryStatus`, `PiHoleAppInfo`, two chart models and `PiHoleApiResult`. |
| Expected behaviour | Domain imports nothing from the other two. |
| Root cause | Types placed where first needed. |
| Evidence | Import scan. |
| User impact | None. |
| Maintenance impact | Domain logic cannot be reused by a widget or tile without UI types. |
| Recommended solution | Move the types inward and map to chart models in the ViewModel. Add one architecture test. No new modules. |
| Alternatives | Drop the domain layer (larger change, no clear gain). |
| Complexity | S |
| Regression tests | Import rule test. |
| Dependencies | None |
| Acceptance criteria | Zero outward imports. |
| Roadmap phase | PA-2 |

<a id="phc-044"></a>
## PHC-044 (P2): Repeated code for trust selection, dialogs, selection and log enums

| Field | Detail |
|---|---|
| Files | `…/data/api`<br>`…/presentation/common/components/DropdownTextField.kt`<br>`…/presentation/logs/view/components/DropdownTextField.kt`<br>`…/di/NetworkModule.kt:93-196`<br>`…/domain/usecases` |
| Category | Technical debt |
| Verification status | Technical debt |
| Confidence | High |
| Screens | None |
| Current behaviour | The trust-all choice is repeated 26 times and four HTTP clients differ in two settings. Two dropdowns, several confirm dialogs, three selection toggles, eight log enums and about 26 use cases that only forward a call. |
| Expected behaviour | One of each. |
| Root cause | Growth by copying. |
| Evidence | Counted in source. |
| User impact | PHC-001 (reused label) and PHC-021 (wrong callback) look like copy mistakes. |
| Maintenance impact | High. |
| Recommended solution | One `HttpClientProvider.forConnection(connection)`; one selection helper; one dropdown; one confirm dialog; delete pass-through use cases as they are touched. No bulk rewrite. |
| Alternatives | Leave pass-through use cases for symmetry. |
| Complexity | M |
| Regression tests | Existing tests plus moved ones. |
| Dependencies | PHC-002, PHC-017 |
| Acceptance criteria | No `if (connection.trustAllCerts)` outside the provider. |
| Roadmap phase | PA-2 |

<a id="phc-045"></a>
## PHC-045 (P2): CI does not run on pull requests or check formatting

| Field | Detail |
|---|---|
| Files | `.github/workflows/ci.yml`<br>`build-logic/convention/src/main/kotlin/eu/wedgess/spotless` |
| Category | Build / CI |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | None |
| Current behaviour | CI runs on push only, so forks and Renovate branches outside `feature/**` are unchecked. Spotless fails with 13 long test names and is not in CI. No dependency or secret scan. |
| Expected behaviour | Checks run on every pull request. |
| Root cause | Configured for direct pushes. |
| Evidence | Workflow file; `spotlessCheck` exit code 1. |
| User impact | None. |
| Maintenance impact | Dependency updates can merge untested. |
| Recommended solution | Add `pull_request`, Spotless, coverage floor, `dependency-review`. Keep signing on push only so forks never see secrets. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Open a test pull request. |
| Dependencies | PHC-018 |
| Acceptance criteria | A pull request shows all checks. |
| Roadmap phase | PA-0 |

<a id="phc-046"></a>
## PHC-046 (P2): Connection status wording and delayed deletion mislead

| Field | Detail |
|---|---|
| Files | `…/presentation/settings/view/components/ConnectionInfoContent.kt:43`<br>`…/data/db/ConnectionDao.kt:41-47`<br>`…/presentation/connections/list/viewmodel/ConnectionsViewModel.kt`<br>`…/presentation/common/components/SwipeToDeleteItem.kt` |
| Category | UX / data integrity |
| Verification status | Reproduced defect |
| Confidence | Medium |
| Screens | Connections |
| Current behaviour | An inactive but reachable instance reads "Disconnected". A deleted connection stays in the database, with its password, until its snackbar closes, and the queries do not exclude it. |
| Expected behaviour | "Active" or "Not active", plus real reachability. Deleted rows are never used. |
| Root cause | The active flag is used as a connectivity state; soft delete is not filtered in SQL. |
| Evidence | "Disconnected" was seen for a healthy instance. Soft delete is by inspection. Swipe also compares offsets in a way that looks wrong for right-to-left layouts. |
| User impact | Confusion; credentials kept longer than expected. |
| Maintenance impact | None. |
| Recommended solution | Fix the wording, add `WHERE IsDeleted = 0`, and purge on start (the use case exists). |
| Alternatives | Confirm then delete, no soft delete (simplest). |
| Complexity | S |
| Regression tests | DAO tests with deleted rows. |
| Dependencies | None |
| Acceptance criteria | A deleted connection is never contacted. |
| Roadmap phase | PA-1 |

<a id="phc-047"></a>
## PHC-047 (P2): The password field allows keyboard suggestions

| Field | Detail |
|---|---|
| Files | `…/presentation/connections/modify/view/components/ModifyConnectionContent.kt:93-96`<br>`…/presentation/connections/modify/view/components/ModifyConnectionAdvancedSettings.kt` |
| Category | Security / input |
| Verification status | Reproduced defect |
| Confidence | High |
| Screens | Connection form |
| Current behaviour | The field uses the normal text keyboard, so the keyboard shows suggestions and may learn the password. |
| Expected behaviour | Password keyboard, no suggestions, autofill support. |
| Root cause | `KeyboardType.Text`. |
| Evidence | On the emulator the suggestion strip was shown, and a stray tap on it appended a word to the password. |
| User impact | Leak to keyboard dictionaries; mistyped passwords. |
| Maintenance impact | None. |
| Recommended solution | `KeyboardType.Password`, `autoCorrectEnabled = false`, `ContentType.Password` semantics. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Compose test of the field's options. |
| Dependencies | None |
| Acceptance criteria | No suggestion strip on password fields. |
| Roadmap phase | PA-1 |

<a id="phc-048"></a>
## PHC-048 (P2): Clear-text HTTP is allowed for every host without a warning

| Field | Detail |
|---|---|
| Files | `app/src/main/AndroidManifest.xml` |
| Category | Security / network |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Connection form |
| Current behaviour | `usesCleartextTraffic="true"`. New connections default to HTTP. |
| Expected behaviour | HTTP stays possible for home networks, with a clear warning, and HTTPS is tried first. |
| Root cause | Pi-hole is often HTTP only. |
| Evidence | Manifest; form defaults. |
| User impact | The admin password crosses the network readable. |
| Maintenance impact | None. |
| Recommended solution | Probe HTTPS first, warn on HTTP to a non-private address, combine with PHC-017. |
| Alternatives | Block HTTP (would break many users). |
| Complexity | S |
| Regression tests | Form tests for the warning. |
| Dependencies | PHC-017 |
| Acceptance criteria | HTTP requires an informed choice. |
| Roadmap phase | PA-1 |

<a id="phc-049"></a>
## PHC-049 (P2): A LAN with no internet may be treated as offline

| Field | Detail |
|---|---|
| Files | `…/data/network/NetworkConnectivityObserverImpl.kt:47-68` |
| Category | Networking |
| Verification status | Unverified hypothesis |
| Confidence | Low |
| Screens | All |
| Current behaviour | The callback asks for `NET_CAPABILITY_INTERNET`, and state is re-read from `activeNetwork` inside `onLost`, where it may be out of date. |
| Expected behaviour | A reachable Pi-hole works without internet and over VPN. |
| Root cause | Internet capability used as a stand-in for "network". |
| Evidence | Not tested. |
| User impact | Possible loss of refresh during an outage, when Pi-hole is most needed. |
| Maintenance impact | None. |
| Recommended solution | Test first. Then drop the capability, include VPN transport and use the callback's own data. |
| Alternatives | Remove the observer and rely on back-off (PHC-007). |
| Complexity | S |
| Regression tests | Instrumented or Robolectric network tests. |
| Dependencies | PHC-007 |
| Acceptance criteria | Refresh continues with internet down and LAN up. |
| Roadmap phase | PA-6 |

<a id="phc-050"></a>
## PHC-050 (P3): Hard-coded English text, no translations

| Field | Detail |
|---|---|
| Files | `…/presentation/app/view/components/dialog/DisableStatusDialog.kt`<br>`…/presentation/logs/view/components/dialogs/LogDetailsDialog.kt:120-140`<br>`app/src/main/res/values/strings.xml` |
| Category | Localisation |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Many |
| Current behaviour | About 20 literals in Compose code; six counts should be plurals; typo "get starteds"; fixed date formats. |
| Expected behaviour | All text in resources. |
| Root cause | None. |
| Evidence | Source and lint. |
| User impact | English only. |
| Maintenance impact | None. |
| Recommended solution | Move literals to resources and enable the lint rule as an error. Translate only when there is demand. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Lint. |
| Dependencies | None |
| Acceptance criteria | No literals in user-facing composables. |
| Roadmap phase | PA-4 |

<a id="phc-051"></a>
## PHC-051 (P3): Side effects can be lost

| Field | Detail |
|---|---|
| Files | `…/presentation/base/SideEffectViewModelImpl.kt` |
| Category | State |
| Verification status | Potential risk |
| Confidence | Medium |
| Screens | All |
| Current behaviour | A conflated channel keeps only the newest effect, and collection is not lifecycle-aware. |
| Expected behaviour | No message lost. |
| Root cause | `Channel.CONFLATED`. |
| Evidence | Inspection. |
| User impact | A missing toast at worst. |
| Maintenance impact | `UiText` with arguments has no equality (probe), which also causes needless state updates. |
| Recommended solution | `Channel.BUFFERED` and `repeatOnLifecycle`; make the `UiText` variants data classes with lists. |
| Alternatives | Model messages as state. |
| Complexity | S |
| Regression tests | Two quick effects are both delivered. |
| Dependencies | None |
| Acceptance criteria | No lost effects. |
| Roadmap phase | PA-2 |

<a id="phc-052"></a>
## PHC-052 (P3): Mixed terms and message styles

| Field | Detail |
|---|---|
| Files | `app/src/main/res/values/strings.xml`<br>`…/presentation/filters`<br>`…/presentation/logs` |
| Category | UX |
| Verification status | Subjective design recommendation |
| Confidence | High |
| Screens | Filters, Logs, dialogs |
| Current behaviour | "Deny List" and "Block List", "Filters" and "rules", toast here and snackbar there, "URL" for a domain, a red cross for an empty list, a tick on blocked rows. The Logs filter is hidden in the overflow menu. |
| Expected behaviour | One vocabulary, matching Pi-hole v6. |
| Root cause | None. |
| Evidence | Screenshots. |
| User impact | Small friction. |
| Maintenance impact | None. |
| Recommended solution | Use Pi-hole's terms (Domains, Allow, Deny); neutral empty icon; show the filter icon. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Screenshot tests. |
| Dependencies | None |
| Acceptance criteria | Vocabulary list applied. |
| Roadmap phase | PA-4 |

<a id="phc-053"></a>
## PHC-053 (P3): Unused theme sets, strings and code

| Field | Detail |
|---|---|
| Files | `…/presentation/theme/Color.kt`<br>`app/src/main/res/values/strings.xml` |
| Category | Technical debt |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | None |
| Current behaviour | Medium and high contrast colour sets, 34 unused resources, v5 test fixtures, scanner text. |
| Expected behaviour | Removed, or contrast sets wired up. |
| Root cause | None. |
| Evidence | Lint and search. |
| User impact | None. |
| Maintenance impact | Noise. |
| Recommended solution | Delete. Consider using the high contrast set for the system contrast setting. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Lint. |
| Dependencies | None |
| Acceptance criteria | Lint reports no unused resources. |
| Roadmap phase | PA-2 |

<a id="phc-054"></a>
## PHC-054 (P3): Splash activity works around the platform splash

| Field | Detail |
|---|---|
| Files | `…/presentation/splash/SplashActivity.kt:28-55` |
| Category | Code quality |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | Start |
| Current behaviour | `installSplashScreen()` runs inside composition after `setContent`, and `startActivity` is called from composition. |
| Expected behaviour | Installed before `super.onCreate`; navigation in an effect. |
| Root cause | None. |
| Evidence | Inspection and lint. |
| User impact | Possible flicker or double launch. |
| Maintenance impact | The main activity is called SplashActivity. |
| Recommended solution | Follow the platform order; merge setup into the navigation graph. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Launch test. |
| Dependencies | None |
| Acceptance criteria | One activity. |
| Roadmap phase | PA-2 |

<a id="phc-055"></a>
## PHC-055 (P3): Outdated dependencies

| Field | Detail |
|---|---|
| Files | `gradle/libs.versions.toml` |
| Category | Dependencies |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | None |
| Current behaviour | Lint lists 31 newer library versions and 11 newer dependency declarations, some overlapping, plus newer Gradle and AGP. A query of 286 resolved packages against OSV returned one advisory: Guava 33.3.1 (GHSA-xxph-c9ww-hj94), brought in through other libraries. |
| Expected behaviour | Current, with no known advisory. |
| Root cause | Renovate updates are not being merged. |
| Evidence | Lint; OSV query on 23 December 2026. |
| User impact | The Guava issue needs untrusted Java deserialisation, which this app does not do. |
| Maintenance impact | ThreeTenABP could be replaced by desugaring; `ktor-client-android`, `-auth` and `-serialization` overlap with what is used. |
| Recommended solution | Merge Renovate updates once CI covers pull requests; drop redundant libraries. |
| Alternatives | None. |
| Complexity | M |
| Regression tests | CI. |
| Dependencies | PHC-045 |
| Acceptance criteria | No advisory in the release classpath. |
| Roadmap phase | PA-6 |

<a id="phc-056"></a>
## PHC-056 (P3): Project housekeeping before publishing

| Field | Detail |
|---|---|
| Files | `README.md`<br>`app/build.gradle.kts` |
| Category | Release |
| Verification status | Confirmed defect |
| Confidence | High |
| Screens | None |
| Current behaviour | README still says "API token", "blocklists and whitelists" and links to Bitbucket coverage. No licence, privacy policy or changelog. Version code is fixed at 1. No monochrome icon. No database migration baseline. |
| Expected behaviour | Ready for public users. |
| Root cause | None. |
| Evidence | Files. |
| User impact | Users cannot tell what is supported. |
| Maintenance impact | Upgrades need a rising version code. |
| Recommended solution | Fix as listed; state Pi-hole v6 only. |
| Alternatives | None. |
| Complexity | S |
| Regression tests | Release checklist. |
| Dependencies | None |
| Acceptance criteria | Checklist in document 15 complete. |
| Roadmap phase | PA-8 |

`…/` stands for `app/src/main/java/eu/wedgess/piholecontrol/`.

## Hypotheses tested and rejected

- **Regex rules containing `/` cannot be deleted.** False: `^ads/x$` was deleted correctly.
- **A rule can be deleted on the wrong instance through the UI.** Not reachable today, because selection mode and dialogs cover the instance switcher. The design risk is PHC-029.
- **An empty log result breaks parsing of `cursor`.** False.
- **A newly added connection does not become active.** False.
- **Polling continues in the background.** False: it stopped within 8 seconds.
