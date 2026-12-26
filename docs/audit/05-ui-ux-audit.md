# 5. UI and UX audit

Run on an Android 15 emulator (1080×2340 at 420 dpi), plus landscape, 200% text, a small phone and a tablet size. Dark theme on every main screen; light theme on Dashboard, Filters, Add rule, Logs and Settings.

## 1. Screen scorecard

Scores out of 10.

| Screen | Clarity | Safety | Feedback | Consistency | Adaptive | Main change needed |
|---|---|---|---|---|---|---|
| App bar and shield | 6 | 4 | 2 | 7 | 6 | Show unknown and time left (PHC-008) |
| Disable dialog | 5 | **2** | 4 | 6 | 3 | No Confirm without a choice (PHC-005) |
| Dashboard | 7 | 9 | 4 | 6 | 4 | Correct time axis, keep data on error (PHC-010, 022) |
| Statistics | 6 | 9 | 4 | 6 | 4 | Distinct colours, true percentages (PHC-027, 031) |
| Filters | 6 | **2** | 5 | 5 | 5 | Safe delete, groups required (PHC-001, 014) |
| Logs | 5 | 8 | 3 | 5 | 5 | Survive unknown values, paging (PHC-006, 025) |
| Tools | 8 | 9 | 8 | 7 | 4 | Keep navigation visible (PHC-011) |
| Local DNS | 7 | 6 | 6 | 7 | 5 | Clear partial results (PHC-028) |
| Diagnosis | 7 | 7 | 6 | 7 | 5 | Only the empty state was seen |
| Settings | 7 | 5 | 5 | 7 | **2** | Scroll, check input (PHC-012, 034) |
| Connections | 5 | 6 | 5 | 6 | 5 | Correct status words (PHC-046) |
| Add or edit connection | 5 | 5 | 3 | 6 | 5 | Validation and lost edits (PHC-013, 020) |

## 2. Main themes

**Dangerous affirmative buttons.** "Confirm" is used for closing, saving and deleting. Use the verb: Delete, Disable for 5 minutes, Save.

**Messages.** Raw exceptions and URLs reach the user (PHC-022). Better: "PiB is not responding. Showing data from 08:16. Retry".

**Navigation.** Back from Settings does not go back (PHC-019), and the bottom bar can vanish (PHC-011).

**Words.** Pi-hole says Domains, Allow and Deny. The app says Filters, Allow List, Deny List and Block List (PHC-052).

![Rule details with Confirm](evidence/rule-details-confirm.png)

## 3. Known defect: bottom navigation bar (PHC-011)

### Root cause

In `PiHoleControlApp.kt:97-104` a `NestedScrollConnection` adds `available.y` in `onPreScroll`. That value is how far the finger moved, before any list has used it. It does not say whether anything scrolled.

- A `verticalScroll` or lazy list still reports drags when all its content fits, so the bar hides.
- One offset is shared by all screens. It is reset only on a Statistics tab change (`:227-229`), so a hidden bar follows the user to a screen where nothing can bring it back.
- The content padding is computed from the same offset (`:108-114`, `:197-207`), so the viewport grows as the bar hides, which adds layout work and moves content.

![Bar hidden although everything fits](evidence/bottom-nav-hidden-clients.png)
![Bar missing on Tools with no way to restore it](evidence/bottom-nav-stranded-tools.png)

### Required behaviour

| Situation | Today | Required |
|---|---|---|
| Content fits, swipe up | Hides (seen on Statistics) | Stays |
| Content scrolls, swipe up | Hides | Stays, or hides if that option is chosen |
| Scroll down again, or reach the top | Shows | Shows |
| Change destination | Offset carried over | Fully shown |
| Change tab inside Statistics | Reset | Fully shown |
| Content shrinks (search, delete, collapse) | May stay hidden | Fully shown if content now fits |
| Rotation or resize | Not tested | Fully shown |
| Dialog, sheet or keyboard open | Not tested | Unchanged by scrolling inside them |
| TalkBack on | Not tested | Always visible |
| Detail screens without the bar | Hidden by route | Hidden by route |

### Recommended solution

**Preferred: always show the bar.** Delete the connection, both offset states and the padding maths. Use `contentPadding` from `Scaffold` and Material `NavigationBar`. The screens are short, there are five destinations, and Material does not require hiding.

**If hiding is wanted:** use Material's `BottomAppBarDefaults.exitAlwaysScrollBehavior()`. Material reacts to *consumed* scroll. Reset `heightOffset` and `contentOffset` when the destination changes, and pass `canScroll` as false with TalkBack on. Keep content padding constant.

Fixing each screen separately would be fragile. The fault is in the shell and should be fixed there.

### Regression tests

Compose tests with real screens and fake data: short list swipe; long list swipe and return; Local DNS → swipe → Back to Tools; all four Statistics tabs; delete rows until content fits; rotate while hidden; 200% text.

### Similar faults elsewhere

- Settings and Tools do not scroll at all (PHC-034).
- `QueryTypesScreen` nests a scrolling column whose adaptive branch can never apply.
- `SwipeToDeleteItem` installs its drag handling twice (PHC-046).

## 4. Design system

Material 3, shared dimensions and light, dark and dynamic colours are in place. Gaps: four fixed card colours that fail contrast (PHC-033), hashed chart colours (PHC-031), wrong dark detection with dynamic colour (PHC-036), about 218 colour values of which the contrast sets are unused (PHC-053), and toast in some places and snackbar in others (PHC-052).

Suggested minimum: one set of semantic colours (blocked, allowed, warning, neutral), one eight-colour chart palette, one confirm dialog, one error banner, one percentage formatter.

## 5. Dashboard and charts

- First chart has wrong times (PHC-010). The two charts use different clock formats.
- Hits in the legend are helpful. Add touch values to the line charts.
- Donut neighbours can share a colour, as shown below.
- Add last updated, blocking time left and a range choice later (PA-7).

![Two of three slices nearly identical](evidence/statistics-colours.png)

## 6. Adaptive layouts

| Setting | Result |
|---|---|
| Landscape phone | Settings cut off with no scroll. Disable dialog fits until Custom is chosen |
| 200% text | Statistics label clipped, dialog buttons break inside words |
| Small phone | "(Clients: …" cut short |
| Tablet 1600×2560 | Stretched phone layout |
| Foldable, split screen | Not tested |

![Settings in landscape](evidence/settings-landscape.png)
![Dialog at 200% text](evidence/font-200.png)
