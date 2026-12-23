# 1. Executive summary

Audit of Pi-hole Control at commit `b801acf3d399fcbca0d361cd8f165f559b95af21`, 23 December 2026. Audit only: no app code was changed.

## Verdict: HOLD for distribution

The app is well organised, but in ordinary use it can delete a rule without asking, use up all login sessions on the wrong Pi-hole, and write the admin password to the phone's log. These are small, local faults. The structure does not need to be replaced.

**Score: 4.3 out of 10.** Findings: **3 P0, 15 P1, 31 P2, 7 P3**, 56 in total.

## The three critical findings

1. **PHC-001.** "Confirm" on the rule details dialog deletes the rule at once.
2. **PHC-002.** An expired session is renewed against the active Pi-hole, not the one that asked. With "Multi-status Change" on, neither server was disabled and the active one ran out of sessions.
3. **PHC-003.** The release build logs the Pi-hole password in clear text.

## Next most important

- Blocking can be disabled with no time limit by pressing Confirm (PHC-005).
- One CAA query makes the log screen fail (PHC-006).
- Refresh stops for good after one failure, and the shield then shows the wrong state (PHC-007, 008).
- Two inputs crash the app (PHC-012, 013).
- Passwords are stored in clear text, and the only option for self-signed certificates is to trust everything (PHC-016, 017).

## Strengths

- Clear layers, consistent patterns and small files.
- 483 fast tests that all pass.
- Current Compose, Material 3 and type-safe navigation.
- Light polling that stops in the background.
- Signed release builds from CI, with no analytics in the source.

## Scorecard

| Category | Score | Weight | Reason |
|---|---|---|---|
| Architecture | 6 | 6 | Clear layers and Hilt wiring; domain imports outward (PHC-043); instance identity is implicit (PHC-029). |
| Code quality | 6 | 4 | Readable and small files; copy errors, closed enums, 222 suppressed detekt entries. |
| DRY | 5 | 2 | 26 trust selections, duplicate enums, dialogs and dropdowns (PHC-044). |
| SOLID | 5.5 | 2 | Interfaces everywhere, but many add nothing and the authenticator has the wrong responsibility (PHC-002). |
| KISS | 5.5 | 2 | Pass-through use cases, hand-built scroll logic, four HTTP clients. |
| Maintainability | 6 | 5 | Good naming and tests around ViewModels; coverage blind until fixed (PHC-018). |
| State management | 3.5 | 9 | Polling freeze, unowned cache, unknown shown as disabled, lost edits (PHC-007, 008, 015, 020). |
| Networking and API integration | 4 | 8 | Works on the happy path; renewal, encoding and closed enums fail (PHC-002, 004, 006). |
| Security | 3 | 10 | Logged and stored clear-text credentials; trust-all TLS (PHC-003, 016, 017). |
| Privacy | 4 | 4 | No analytics and no third-party traffic seen in code; DNS history logged; dormant Google components (PHC-003, 038). |
| Reliability | 3.5 | 9 | Two crashes from ordinary input, no recovery after an outage (PHC-007, 012, 013). |
| Performance | 5.5 | 4 | Light polling and prompt background stop; unshrunk 42 MB APK (PHC-038, 039). |
| UI/UX | 5 | 7 | Pleasant and familiar; dangerous dialogs and navigation faults (PHC-001, 005, 011, 019). |
| Design consistency | 6 | 3 | Material 3 and shared dimensions; mixed terms and message styles (PHC-052). |
| Accessibility | 3 | 5 | Unnamed controls, low contrast, clipped at 200% text (PHC-032 to 034). |
| Adaptive layouts | 3 | 2 | Phone portrait only (PHC-034, 035). |
| Unit testing | 6 | 5 | 483 fast tests; several assert the wrong behaviour; 69.9% line, 54.8% branch. |
| Integration testing | 1.5 | 3 | No HTTP-level or contract tests. |
| UI testing | 1 | 2 | Two instrumented tests, neither in CI. |
| Build and CI | 6 | 3 | Signed release and quality checks; no pull-request runs, broken coverage (PHC-018, 045). |
| Feature completeness | 4 | 3 | Core monitoring and domain rules only; no lists, gravity, groups or clients. |
| Production readiness | 3 | 2 | Three P0 findings open. |
| **Weighted total** | **4.32** | **100** | |

**Method.** Each category is scored from the evidence: 9 to 10 excellent, 7 to 8 good, 5 to 6 workable with clear gaps, 3 to 4 serious faults in normal use, 1 to 2 mostly absent. The total is the sum of score × weight ÷ 100. Weights favour security, state, reliability and networking, because this app controls a network service. The plain average is 4.36.

## Leave unchanged

Single module, Hilt, Ktor, SQLDelight, DataStore, Vico, the Root/Screen split, the contract pattern, and the connection triggers.

## Next step

Decide on PA-0 and PA-1 in the [roadmap](14-implementation-roadmap.md). Three choices are needed:

1. Bottom bar: always visible (recommended) or hide on scroll.
2. Remove the unused camera and barcode libraries.
3. Allow build-file changes to repair coverage.

## Documents

[Architecture](02-architecture-audit.md) · [Code quality](03-code-quality-audit.md) · [State](04-state-management-audit.md) · [UI and UX](05-ui-ux-audit.md) · [Features](06-feature-completeness.md) · [API](07-api-compatibility.md) · [Security](08-security-and-privacy.md) · [Performance](09-performance-audit.md) · [Accessibility](10-accessibility-audit.md) · [Tests](11-testing-and-coverage.md) · [Build and CI](12-build-and-ci.md) · [Findings](13-findings-register.md) · [Roadmap](14-implementation-roadmap.md) · [Readiness](15-production-readiness.md) · [Evidence](16-verification-evidence.md)
