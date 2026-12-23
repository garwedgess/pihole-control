# Coverage exclusions

The rules are in `build-logic/convention/src/main/kotlin/eu/wedgess/jacoco/CoverageScope.kt`. A class is left out for one of two reasons: a tool wrote it, or it is a Compose function that only draws. "Hard to test" is not a reason.

## The 29 original exclusions

There were no comments or history explaining them, so "why" is read from the class names. "Lines returned" are hand-written lines that count again. Folders overlap, so the rows add up to more than the 1,388 lines in total.

| Pattern | What it covers | Why it was there | Decision | Lines returned |
|---|---|---|---|---|
| `**/R.class` | Android resource ids | Generated | Keep | 0 |
| `**/R$*.class` | Android resource ids | Generated | Keep | 0 |
| `**/BuildConfig.*` | Build constants. None exist now | Generated | Keep | 0 |
| `**/Manifest*.*` | Permission constants. None exist now | Generated | Keep | 0 |
| `**/hilt_aggregated_deps/**` | Hilt metadata | Generated | Keep | 0 |
| `**/*_Hilt*.class` | Hilt modules and components | Generated | Keep | 0 |
| `**/Hilt_*.class` | Hilt base classes | Generated | Keep | 0 |
| `**/data/api/**/fakes/**` | Nothing. The folder is gone | Old fakes | **Remove** | 0 |
| `**/presentation/**/view/**` | Screens, and the root `PiHoleControlApp` that decides on the bottom bar | Compose UI | **Narrow** to drawing functions | 238 |
| `**/presentation/**/components/**` | Components, chart geometry and models | Compose UI | **Narrow**; geometry and models count | 172 |
| `**/presentation/compose/**` | Shared UI, `UIResult`, selectable dates | Compose UI | **Narrow** | 20 |
| `**/connections/list/extensions/SnackbarExt*.*` | Which action a snackbar leads to | Not known | **Remove** | 51 |
| `**/logs/extensions/LogEntryInfoExt.*` | Nothing: the pattern lacks the `Kt` suffix | Not known | **Remove** | 0 |
| `**/logs/extensions/LogEntryStatusExt.*` | Nothing, same reason | Not known | **Remove** | 0 |
| `**/presentation/common/**` | Shared dialogs and the selection model | Compose UI | **Narrow**; `SelectionMode` counts | 55 |
| `**/presentation/theme/**` | Colours and type | No behaviour | Keep | 0 |
| `**/presentation/**/navigation/**` | Routes, and the `*Root` functions that turn effects into messages and navigation | Seen as wiring | **Remove** | 583 |
| `**/presentation/**/FilterRuleInfo*` | Rule model and mapper | Not known | **Remove** | 33 |
| `**/presentation/**/LogEntryInfo*` | Log model and mapper | Not known | **Remove** | 49 |
| `**/presentation/**/logs/extensions/**` | Mapping of query states, where PHC-006 lives | Not known | **Remove** | 51 |
| `**/utils/*ColorGenerator*.*` | Colour assignment for clients | Not known | **Remove** | 89 |
| `**/utils/*UiText*.*` | Text resolution | Needs a context | **Remove** | 21 |
| `**/data/utils/*AllCertsTrustManager*.*` | The class that accepts every certificate | Not known | **Remove**: security code | 4 |
| `**/utils/*DefaultDispatchers*.*` | Dispatcher choice | Trivial | **Remove** | 4 |
| `**/utils/extensions/*ColorExt*.*` | Colour calculation | Not known | **Remove** | 7 |
| `**/utils/extensions/*BorderExt*.*` | A drawing modifier | Compose UI | Keep | 0 |
| `**/*Application*.*` | The application class and generated Hilt classes | Mostly generated | **Narrow** to generated classes | 5 |
| `**/utils/vico/**` | Chart markers | Compose UI | **Narrow** to the drawing functions | 7 |
| `**/di/**` | HTTP client setup: trust, authentication, logging | Seen as wiring | **Remove**: PHC-003 and PHC-017 live here | 143 |

## Current rules

| Rule | Behaviour that could hide there | How it is tested instead |
|---|---|---|
| Android resources, Hilt, Dagger, SQLDelight and protobuf output | None that the project wrote. The `.sq` queries are its own | `ConnectionDaoTest` runs the queries on a database; Hilt fails the build on a wiring error |
| Compose functions in `view`, `components`, `compose` and `tabs` | Which event a button sends, and which button is enabled. PHC-001 was hidden like this | Compose tests that click the real dialog and check what reaches the repository; emulator journeys |
| Theme, borders, chart markers | Contrast and layout | By eye; PHC-033 and PHC-036 are open |
| Preview sample data | None | Not needed |

Only the functions of a drawing file are left out. Classes in the same folders count. `DonutChartUtils`, `DonutChartCollectionExt` and `PiHoleControlApp` sit in drawing folders but calculate or hold state, so they are named as exceptions and count.

## Logic that is still hidden

The acceptance review found small pieces of logic among the drawing functions (PHC-066):

- `DonutChart`: which slice was tapped (`handleCanvasTap`, `isInsideAngle`);
- `DiagnosisMessageItem`: the text of a time (`formattedTimestamp`);
- the `*Root` functions of the statistics tabs. They are in a `navigation` folder, but also under `tabs`, so the table above is wrong about them.

They stay excluded for now, so the eligible figure is slightly too good. Move them out of the drawing files, or add them to the exceptions, when those screens are changed.

## Adding an exclusion

Say in this file what is excluded, why, and how its behaviour is tested. Compare `coverageReport` with `rawCoverageReport` before and after.
