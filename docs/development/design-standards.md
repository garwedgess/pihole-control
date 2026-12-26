# Design and interaction standards

For every new screen, and for old ones when they are changed. Material 3 is the design system; this says how the app
uses it. It is not the visual redesign (PA-4). Where an existing screen differs, the last section says so.

## Look

| Subject | Rule |
|---|---|
| Colours | `MaterialTheme.colorScheme` only. No colour literal in a screen |
| Status colours | The `ColorScheme` extensions in `theme/Color.kt` (`adBlockingEnabled`, `adBlockingDisabled`, the four summary backgrounds). Colour is never the only sign: add words or an icon with a name. A new status gets a light and a dark value there |
| Text | `MaterialTheme.typography` styles, no sizes in a screen. Screen state title `headlineSmall`, section title `titleMedium`, body `bodyMedium` |
| Spacing | `PiHoleControlTheme.dimens.padding`. A new literal `dp` needs a reason |
| Icons | `Icons.Outlined` (`AutoMirrored` where direction matters). Filled only to show a selected state |
| Text for people | String resources, including content descriptions |

## Screens

- The bottom navigation stays visible on all primary screens, also while items are selected.
- One scrolling list per screen, `LazyColumn` with a stable `key` that includes what makes the item itself, not its position.
- Screens scroll at large text sizes and in landscape (`ScrollAdaptiveColumn` or `verticalScroll`).
- State lives in the view model as one immutable state; screens take state and callbacks, so that they can be tested.

## States

Every screen that reads from a Pi-hole has all of these, through `UIResult` and its `Compose` function:

| State | Component | Rule |
|---|---|---|
| Loading | `LoadingContent` | Only when there is nothing to show yet. A refresh keeps the old data on screen |
| Empty | `EmptyContent` | Only when the Pi-hole said there is nothing. Say what would appear here. A search or filter that hides everything offers to clear it |
| Error | `ErrorContent` with retry | Never shown as empty, and never as "off" |
| Out of date | `DataFreshnessNote` | Old data is marked and says when it was read |

A failure message comes from `Throwable.toFailureText()`. Never show the words of an exception. A new kind of failure
gets its own string that says what was changed and what was not.

## Changes to a Pi-hole

| Case | Rule |
|---|---|
| Target | A form or confirmation keeps the connection it was opened for, and names the Pi-hole when there is more than one |
| Running | `LoadingDialog` or a disabled button. No second submit |
| Success | The list shows the result, read again from the Pi-hole. A short message only if the screen does not show it |
| Refused | The form stays open with what was typed, with the reason (`ProblemText`) |
| Outcome unknown | Say so, and reload. Never claim success or failure |
| Part succeeded | Say which part, by name (`NotDeletedDialog` for deletions). Read `processed.errors`: Pi-hole answers 201 also when an item failed |

## Destructive actions

A dialog (`AlertMessageDialog`) that names what will be removed and from where, with a verb on the button ("Delete
rules", not "OK"). Undo instead of a dialog only where nothing has left the phone yet (removing a connection). Actions
that cannot be undone on the Pi-hole (flush, restore, restart) also say what will stop working meanwhile.

## Forms and sheets

- Labels on every field, errors under the field, the keyboard type that fits.
- Passwords are never written into saved state. Say that they have to be typed again.
- Other fields survive process death.
- A bottom sheet is for filtering and choosing; a dialog for confirming and short forms; a screen for anything longer.

## Accessibility

- Every control that is only a picture has a name; pictures beside words have none. `ControlNamesTest` checks examples,
  not every control, so add each new one there.
- Touch targets at least 48 dp. A row with a switch or a checkbox is one control.
- Messages that appear without being asked for are announced (`liveRegion = Polite`), once, not on every refresh.
- A swipe or long press is never the only way to an action.
- Charts have a text alternative.

## Width

Phones first. Content does not assume a width; long lines are limited on wide screens. Two-pane layouts are PA-4.

## Where today's screens differ

| Difference | Finding |
|---|---|
| Summary cards and coloured labels have faint text | PHC-033 |
| Charts are hard to tell apart and have no text alternative | PHC-031 |
| No layout for tablets or foldables | PHC-035 |
| Mixed terms and message styles | PHC-052 |
| Delete is behind a swipe or long press on some lists | PA-4 |
| Large-text dialog buttons, navigation bar at 200% text, white splash screen in dark mode | PA-4 |
