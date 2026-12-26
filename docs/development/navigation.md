# Where features live

The bottom navigation keeps its five destinations. Everything that manages a Pi-hole is under **Tools**, one screen per
subject, grouped into sections. A feature gets a row there, not a destination of its own.

| Section | Rows | Feature ([roadmap](../remediation/pa-5-roadmap.md)) | State |
|---|---|---|---|
| Blocking | Groups | F1 | Built |
| | Lists (block and allow tabs) | F2 | Built |
| | Update lists (gravity) | F3 | Planned |
| Devices | Clients | F4, F5 | Planned |
| Network | Local DNS (records, later aliases) | F8 | Records built |
| | Upstream DNS | F8 | Planned |
| Pi-hole | Server (information, actions, backup) | F9, F10, F12, F13 | Planned |
| | Settings of the Pi-hole | F11 | Planned |
| | Diagnosis | F9 | Built |

A section appears with its first screen. Rows that are planned are not shown.

Outside Tools:

| Feature | Place |
|---|---|
| Query history and filters (F6) | Logs |
| Query details and "why" (F7) | A sheet from a row in Logs |
| Domain rules | Filters, as today |
| Connections and app settings | The menu, as today |

## Rules

- A screen under Tools has a back button and no bottom bar, as Local DNS and Diagnosis have. The bottom bar stays on
  the five main screens.
- Every screen under Tools manages the selected Pi-hole and says which one in its dialogs.
- Five rows or so fit a section. A section that outgrows that becomes a screen of its own before the Tools list does.

## Considered

| Alternative | Why not |
|---|---|
| A sixth bottom destination "Manage" | Material allows at most five, and Tools already is that place |
| Groups and lists as tabs under Filters | Filters is about single domains. Lists and groups are set up once and rarely read, and would push the common task down |
| A navigation drawer | A second way to navigate, and the bottom bar was decided to stay |
