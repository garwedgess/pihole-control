# 10. Accessibility audit

Reference: WCAG 2.2 AA. Method: accessibility tree dumps, calculated contrast and 200% text. **TalkBack, Switch Access and keyboard use were not run.** Score: **3/10**.

| WCAG | Result | Finding |
|---|---|---|
| 1.1.1 Text alternatives | Fail. Shield, add and expand buttons have no name. Charts have none | PHC-031, 032 |
| 1.3.1 Relationships | Fail. Checkbox labels are not linked to boxes | PHC-032 |
| 1.4.1 Use of colour | Fail. The shield state and chart series rely on colour, although the shield icon also changes | PHC-008, 031 |
| 1.4.3 Text contrast | Fail on light theme cards | PHC-033 |
| 1.4.4 Resize text | Fail. Navigation label clipped, words broken | PHC-034 |
| 1.4.10 Reflow | Fail in landscape: Settings unreachable | PHC-034 |
| 1.4.11 Non-text contrast | Fail for adjacent chart colours | PHC-031 |
| 2.5.7 Dragging | Pass by inspection. Connections can also be deleted with a button, although the button that reveals it has no name | PHC-032 |
| 2.5.8 Target size | No failure seen; not measured everywhere | None |
| 3.3.1 Error identification | Fail. "%s is not a valid host" | PHC-013 |
| 3.3.4 Error prevention | Fail. Delete without confirmation | PHC-001 |
| 4.1.3 Status messages | Not verified | None |

## Contrast on light theme cards

| Card | White text | White at 80% | White at 60% | Needed |
|---|---|---|---|---|
| Blue #00C0EF | 2.15 | 1.81 | 1.54 | 4.5 |
| Orange #F39C12 | 2.19 | 1.88 | 1.60 | 4.5 |
| Green #00A65A | 3.18 | 2.53 | 2.00 | 4.5 |
| Red #DD4B39 | 4.09 | 3.13 | 2.36 | 4.5 |

## Order of work

1. Name the shield and all icon buttons, with state ("Blocking on. Double tap to disable").
2. Make Settings and dialogs scroll.
3. Fix the card colours.
4. Add a text summary to each chart.
5. Add accessibility checks to Compose tests, then do one full TalkBack pass on a phone.
