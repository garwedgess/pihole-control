# 4. State management audit

Score: **3.5/10**. The pattern is good: immutable state, events in, `stateIn(WhileSubscribed(5000))`. The faults are in what the state means.

## Main problems

1. **Refresh does not recover** (PHC-007). One failure changes a mode variable, and nothing changes it back.
2. **Data has no owner or age** (PHC-015, 022). State says neither which Pi-hole nor when.
3. **Unknown is shown as a fact** (PHC-008). Unreachable becomes "disabled".
4. **Refresh and first load share one result type** (PHC-022). A failed refresh wipes good data.
5. **Input state is not saved** (PHC-020).
6. **View state and query state are mixed** (PHC-024). Opening a sheet causes a request.

```mermaid
stateDiagram-v2
  [*] --> Automatic
  Automatic --> Automatic: success, wait, refresh
  Automatic --> Manual: one failure
  Manual --> Automatic2: user taps Retry, success
  Automatic2 --> Automatic2: nothing scheduled, frozen
  note right of Automatic2: Mode says Automatic but no timer runs
```

## Screen by screen

| Screen | Source of truth | Loading, empty, error | Survives rotation | Survives process death | Follows instance change | Main issues | Rating |
|---|---|---|---|---|---|---|---|
| App shell and shield | `AppViewModel` | No unknown state | Yes | Reloads | Yes | PHC-007, 008, 009 | Poor |
| Dashboard | `DashboardViewModel` | Error replaces data | Yes | Reloads | Late: old data until response | PHC-007, 010, 015, 022 | Poor |
| Statistics, 4 tabs | One ViewModel each | Error replaces data | Yes | Selected slice lost | Late | PHC-007, 015, 027 | Fair |
| Filters | `FiltersViewModel` and one tab ViewModel per list | Good | Dialog state yes | Search and dialog lost | Late | PHC-001, 014, 028, 029 | Fair |
| Logs | Three flows in `LogsViewModel` | Controls missing outside loaded state | Yes | Filters lost | Late | PHC-006, 024, 026 | Poor |
| Tools | Static | Not needed | Yes | Yes | Not needed | PHC-011 | Good |
| Local DNS | `LocalDnsViewModel` | Present | Yes | Dialog lost | **No**: loads once | PHC-028, 029, 041 | Fair |
| Diagnosis | `DiagnosisViewModel` | Present | Yes | Reloads | **No**: loads once | PHC-029, 041 | Fair |
| Settings | DataStore flow | Dialog input unchecked | Yes | Dialog lost | Yes | PHC-012, 034 | Fair |
| Connections | Database flow | Good | Yes | Pending deletes remain | Yes | PHC-046 | Fair |
| Add or edit connection | ViewModel | Field errors do not block Save | **No: edits lost** | **No** | Not needed | PHC-013, 020, 021, 023 | Poor |
| First-run setup | Same form in its own activity | Same | See note | No | Not needed | PHC-013, 054 | Fair |
| Local network permission | Checked on resume | Good | Yes | Yes | Not needed | PHC-041 | Good |

Rotation was run on Edit connection only. Other rotation and all process-death entries come from reading the code. For first-run setup, rotation was not tested.

## Recommended state shape

```kotlin
data class Snapshot<T>(val connectionId: UUID, val data: T, val updatedAt: Instant)

sealed interface ScreenState<out T> {
    data object Loading : ScreenState<Nothing>
    data class Loaded<T>(val snapshot: Snapshot<T>, val refreshError: PiHoleError? = null) : ScreenState<T>
    data class Failed(val error: PiHoleError) : ScreenState<Nothing>
}
```

A loaded screen keeps its data and shows a small "Not updated since 08:16" note. This needs no new library.

## Tests needed

- Failure, then recovery, with the original interval kept.
- Instance change online and offline: no old data under the new name.
- Refresh failure after success keeps the data.
- Ten keystrokes cause one search.
- Recreate the edit form with unsaved changes.
