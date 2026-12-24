# What refreshes, when and why

Made for PA-1 Batch E. "Before" is the code of `4d3dd8a`.

## The loops

Each row is one `PeriodicRefreshUseCase`, which reads, tells the result and waits, again and again.

| Data | Owner | Interval | Runs while |
|---|---|---|---|
| Blocking status, shown in the app bar | `AppViewModel` → `FetchAppInfoUseCase` → `FetchStatusUseCase` | Setting (default 5 s), or when a timer ends | The app is visible, whatever the screen |
| Dashboard summary | `DashboardViewModel` → `FetchDashboardInfoUseCase` | Setting | Home is visible |
| Dashboard, queries over time | same | Setting | same |
| Dashboard, clients over time | same | Setting | same |
| Query log | `LogsViewModel` → `FetchLogsUseCase` | Setting, or 1 s when "live" is on | Logs is visible |
| Allow list, Deny list (one loop each) | `FilterTabViewModel` → `FetchFilterRulesUseCase` | 60 s | That tab is visible |
| Statistics: query types, servers, domains, clients (one loop each) | the four ViewModels of Statistics | Setting | That tab is visible |

## Read once

| Data | Owner | When | Why it is not polled |
|---|---|---|---|
| Local DNS records | `LocalDnsViewModel` | On opening, on switching, after a change, on "Refresh" | Only changes when someone edits it. Its age is shown instead |
| Diagnosis messages | `DiagnosisViewModel` | same | same |
| Groups in the rule form | `FiltersViewModel` | When the form opens | Must not change while someone chooses |
| Names and clients for the log filter | `LogsViewModel` → `FetchLogFilterSuggestionsUseCase` | On opening Logs and on switching | Suggestions only |
| List of connections, selected connection | Database | When the database changes. No request | Local |
| Network state for the banner | `AppViewModel` | When Android reports a change. No request | Local |

There is no screen with server information, no background work, no widget and no saved copy of any of this data. Local DNS and Diagnosis can be pulled down to refresh;
"refresh" in this document is Retry or Refresh on the screen.

## How it behaves

| | Before | Now |
|---|---|---|
| Ends | 5 s after the screen is gone | The same |
| Cancelled by | Leaving, switching, another interval | The same. Cancelling is not a failure |
| Whose data | A new read for every selected connection, since Batch D | The same, and every result names its connection, also a failed one |
| After a failure | **Stopped.** Waited for a manual refresh, and stayed stopped after one that worked | Interval, twice, four times … up to 60 s. Then goes on |
| Without a network, according to Android | **No request at all** | Goes on at the slow pace. Android can be wrong about a home network |
| Network returns | One read, if the failure came first | One read after one second of quiet |
| Password refused | The loop had stopped anyway | Waits for Retry, or for an edited connection. No request |
| Other sign-in problem (server error, time-out) | Stopped | Treated like any failure |
| Session ended | Renewed inside the request, once for all loops (Batch B) | The same |
| "Too many requests" | Stopped | At least as long as the server asked for, up to 10 minutes |
| Manual refresh | One read. During a read it could start another | One read. During a read it is remembered once |
| Retry on one screen | Only that screen. The shield stayed wrong | Everything that waits after a failure, also the shield. What is read normally is left alone |
| Interval of the screen | Forgotten after a failure: rules went from 60 s to the setting | An argument that stays |
| What stays on the screen | Dashboard: the old data with a message for each failure. Others: replaced by an error | The old data with its age. An error page only when there is nothing to show |

## Duplicates that were found

| What | Before | Now |
|---|---|---|
| Two loops for the same data | None | None |
| Dashboard | One loop with three requests that waited for each other and failed together | Three loops. One slow part does not hold up the others, and one that fails does not hide them |
| Opening the filter sheet of the log, or a section of it | Started the log again with every tap | Only what changes the question asks again |
| Work left behind by Logs | Each visit left a listener behind that asked for suggestions after every switch | Ends with the screen |
| Set-up per round | Every round registered for network changes and read the list of connections again | Once per loop |
| Allow and Deny list while swiping | Both run for up to 5 s | The same. Two requests a minute, not worth a mechanism |
| Status read after a change of blocking | One extra read | The same, on purpose |

## The common cause

All loops used one class, so PHC-007 had one cause and has one correction. There was no second place to change, and no reason
for a manager above the loops: at any time one screen and the status run, and they do not ask for the same thing.
