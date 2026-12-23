# 3. Code quality audit

## Principles

| Principle | Example of the problem | Better | ID |
|---|---|---|---|
| DRY | `if (connection.trustAllCerts) … else …` appears 26 times | One client provider | PHC-044 |
| DRY | Log type, status, reply and DNSSEC enums and serializers exist in both data and domain | One definition with an `Unknown` case | PHC-006 |
| DRY | Two `DropdownTextField` files, three selection toggles | One each | PHC-044 |
| SRP | The authenticator chooses a connection, logs in, saves a row and retries | Session class per connection | PHC-002 |
| SRP | `PiHoleControlApp` handles theme, navigation, scroll physics, snackbars and dialogs | Remove the scroll code | PHC-011 |
| DIP | Domain imports chart and UI types | Map in the ViewModel | PHC-043 |
| KISS | Disable duration is a preset, a sentinel and two text fields | One sealed value | PHC-005 |
| KISS | Refresh mode is a mutable variable shared by flow restarts | A plain loop | PHC-007 |
| YAGNI | Unused group update and delete, contrast themes, scanner strings, camera libraries | Delete | PHC-030, 038, 053 |

Of 48 use cases, about 26 only forward one call. They do little harm. Remove them when touched, not in one sweep.

## Where removing code is the best fix

- Scroll-hiding of the bottom bar (PHC-011).
- CameraX and ML Kit (PHC-038).
- `DoublePressToExitBackHandler` on Settings (PHC-019).
- HTTP body logging (PHC-003).
- The realm field, if no proxy needs it (PHC-021).

## Copy and paste faults

PHC-001 (button text reused from another dialog) and PHC-021 (wrong event on Realm) are both one-line mistakes that no test or reviewer caught.

## Static analysis

| Tool | Result |
|---|---|
| Detekt | Passes, with **222** suppressed entries in the baseline. About 70 look stale. |
| Main suppressed rules | 53 MagicNumber, 49 ConstructorParameterNaming, 47 ModifierMissing, 19 LongParameterList, 8 TooManyFunctions |
| Android lint | 0 errors. Notable warnings: 34 unused resources, 6 missing plurals |
| Spotless | **Fails**: 13 long lines in tests. Not run in CI (PHC-045) |

Two suppressed `SwallowedException` entries deserve real fixes. The `ConstructorParameterNaming` group could be resolved by a rule setting instead of entries. Shrink the baseline as files are touched, and fail CI if it grows.

## Good practice to keep

Small files, contracts with explicit `UiState`, `Event` and `SideEffect` types, constructor injection everywhere, theme-based dimensions, and previews for most components.
