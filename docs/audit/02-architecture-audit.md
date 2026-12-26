# 2. Architecture audit

IDs refer to the [findings register](13-findings-register.md).

## Current structure

One `:app` module plus `build-logic`. 417 main Kotlin files, 22,896 lines. MVVM with use cases, repositories and Hilt.

```mermaid
flowchart TD
  UI[Compose screens and Root composables] --> VM[ViewModels]
  VM --> UC[48 use cases]
  UC --> RI[Repository interfaces]
  RI -.implemented by.-> R[Repositories]
  R --> API[Ktor API services] --> P[(Pi-hole v6)]
  R --> DB[(SQLDelight: connections)]
  R --> DS[(DataStore: preferences)]
  API -.401.-> AUTH[SessionIdAuthenticator]
  AUTH -->|reads the ACTIVE connection| DB
  UC -.8 outward imports.-> VM
```

The red-flag edges are the authenticator reading the active connection (PHC-002) and the outward imports (PHC-043).

## How a failure spreads today

```mermaid
sequenceDiagram
  participant U as User
  participant App
  participant A as Pi-hole A (idle, session expired)
  participant B as Pi-hole B (active)
  U->>App: Disable 5 min, all connections
  App->>A: POST /dns/blocking (old SID of A)
  A-->>App: 401
  loop up to 20 times
    App->>B: POST /auth
    B-->>App: new SID of B
    App->>A: retry with SID of B
    A-->>App: 401
  end
  App--xU: no message, nothing disabled, B has no free seats
```

## What is sound

- Layers, naming and dependency injection are consistent. Screens receive state and events, not ViewModels.
- `Root` composables separate wiring from drawing, which makes screens testable.
- The connection schema uses triggers so that only one connection is active.
- Upstream flows stop when the app leaves the foreground.

## Assessment

| Area | Assessment | Findings |
|---|---|---|
| Layering | Good, with 8 outward imports in domain | PHC-043 |
| Instance identity | Weak: "active connection" is looked up at call time in the authenticator and use cases | PHC-002, 015, 029 |
| Error model | Weak: strings inside `Exception` | PHC-022 |
| Networking set-up | Four clients where one provider would do | PHC-044 |
| Navigation | Type-safe routes, but default back-stack options and a hand-made scroll bar | PHC-011, 019 |
| Entry point | Two activities; the main one is called `SplashActivity` | PHC-054 |
| Modules | One module is right for this size | None |

## Target architecture

Keep the present structure. Make four changes:

1. **Requests carry their connection.** `HttpClientProvider.forConnection(connection)` picks TLS trust, session and proxy login.
2. **Session renewal belongs to a connection**, with one lock each.
3. **Polling is one loop** that emits data tagged with connection id and time.
4. **Errors are a small sealed type**, turned into text only in the UI.

```mermaid
flowchart LR
  VM[ViewModel: state has connectionId] --> UC[Use case with connectionId] --> R[Repository]
  R --> S[Session for that connection, one lock]
  S --> C[Client for that connection] --> P[(That Pi-hole)]
```

## Not recommended

Multi-module split, an MVI framework, replacing Hilt, Ktor, SQLDelight or Vico, an offline cache of query logs, or a bulk rewrite of use cases. None would fix a finding in this audit.
