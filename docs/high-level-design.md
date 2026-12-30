# High Level Design
**Purpose:** the overall shape of Cadarn: its parts, how they talk to each other, and the decisions that cut across the frontend and backend. The detailed design docs for each side follow from this one. Requirement IDs (P1, R2, N1…) refer to *Cadarn - Scope & Requirements*.

## 1. System overview
```mermaid
flowchart LR
    subgraph Phone["Android phone"]
        UI[React Native UI]
        LDB[(Local SQLite)]
        SYNC[Sync engine]
        UI --> LDB
        SYNC --> LDB
    end

    subgraph VPS["VPS (Docker Compose)"]
        RP[Reverse proxy - HTTPS]
        API[Spring Boot API]
        BE[Progression engine - Java]
        DB[(PostgreSQL)]
        RP --> API
        API --> BE
        API --> DB
    end

    SYNC -- "HTTPS + API key, JSON" --> RP
    GH[GitHub Actions] -. "tests, image, APK" .-> VPS
```

| Part                                | Responsibility                                                                                          |
| ----------------------------------- | ------------------------------------------------------------------------------------------------------- |
| App (bare React Native, TypeScript) | Shows the next session, logs sets, works offline. Holds the active program instance's structure, the server's targets for the next one or two sessions, and unsynced changes |
| Sync engine                         | Pushes local changes when there's signal and pulls the server's state and targets back                  |
| Spring Boot API                     | REST API, validation, persistence and progression calculation                                           |
| Backend progression engine          | The only place targets and TMs are calculated                                                           |
| PostgreSQL                          | All persistent data. Reachable only on the internal Docker network                                      |
| Reverse proxy                       | TLS termination and certificates. The only container with public ports                                  |

## 2. Key decisions
| ID  | Decision                                                                                                                                                                                         | Why                                                                                                                            | Requirements          |
| --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------ | --------------------- |
| D1  | **Progression state is derived, not stored.** Targets and TMs are recalculated by replaying the instance's logs in program order, starting from its starting weights                                  | Targets are never entered by hand, editing the past "just works" by replaying again, and the skip rules become "apply nothing" | R1, R2, R7            |
| D2  | **The progression engine is a pure core** with no Spring, database or HTTP dependencies: program + starting weights + logs + bodyweights in, targets and state out                               | Easy to test exhaustively, including the 12-week simulation                                                                    | R1–R12, done criteria |
| D3  | **Targets are calculated only on the server.** The phone caches the server's targets for the next one or two sessions and has no progression logic. Offline, a cached target that an unsynced change could affect is marked "may change" until the next sync (§5) | One implementation and one test suite. A stale target is rare: each slot comes up about once a week, and the phone usually syncs between sessions | N1, R1, R6 |
| D4  | **Progression methods are plugins.** Each method implements one interface and is registered by ID. Each slot names a method and gives it method-specific parameters                              | A new method adds a class and touches nothing that exists. A new program using existing methods is only data                   | P2, P7, N6            |
| D5  | **Program structure is data.** Templates (mesos → weeks → days → slots) live in database tables. The MVP loads them from a seed file through the same service the future editing API will use    | Editing in the app later means adding endpoints, not reshaping the model                                                       | P1, P7, P8            |
| D6  | **Template vs instance.** A *program template* is the structure. A *program instance* is one go through it, with chosen exercises and starting weights. Only one instance is active at a time                   | Keeps the reusable structure apart from personal data, and starting a new program is creating a new instance                        | P3, P4, P9            |
| D7  | **Session order is a position, not a date.** An instance has a cursor (meso, week, day) that moves on when a session is completed or skipped                                                           | A missed day doesn't skip a session                                                                                            | S2, S5                |
| D8  | **Offline first on the phone.** The UI reads from and writes to local SQLite. Writes also go into an outbox the sync engine drains                                                               | Logging never waits on the network                                                                                             | N1, N7                |
| D9  | **Client-generated IDs and idempotent writes.** Sessions, exercise logs, sets, exercises and bodyweight entries get UUIDs on the phone and are sent with `PUT` | Retrying a sync can't create duplicates                                                                                        | N1                    |
| D10 | **Calculations run as a pipeline:** method → load resolution → rounding (§4.3)                                                                                                                   | Methods don't need to know about bodyweight or plates. Raw values are kept and only rounded values are shown                   | R6, R8–R12            |
| D11 | **Progression state belongs to the slot assignment. History belongs to the exercise.** A swap ends one assignment and starts another with a new starting weight, at the same position in the instance | The swap keeps its place in the program (including deloads), and the old exercise's history stays intact                       | E3, E4                |

## 3. Domain model
```mermaid
erDiagram
    EXERCISE ||--o{ EXERCISE : "parent of (display only)"
    PROGRAM_TEMPLATE ||--|{ MESOCYCLE : has
    MESOCYCLE ||--|{ WEEK : has
    WEEK ||--|{ TRAINING_DAY : has
    TRAINING_DAY ||--|{ SLOT : has
    PROGRAM_TEMPLATE ||--o{ PROGRAM_INSTANCE : "instantiated as"
    PROGRAM_INSTANCE ||--|{ SLOT_ASSIGNMENT : has
    SLOT ||--o{ SLOT_ASSIGNMENT : "filled by"
    EXERCISE ||--o{ SLOT_ASSIGNMENT : "assigned in"
    PROGRAM_INSTANCE ||--o{ SESSION_LOG : has
    SESSION_LOG ||--o{ EXERCISE_LOG : has
    EXERCISE_LOG ||--o{ SET_LOG : has
    BODYWEIGHT_ENTRY
```

| Entity | Key contents |
|---|---|
| Exercise | Name, equipment, rounding increment, load type (external / bodyweight-plus / bodyweight-only), assistance display preference (R11), optional parent |
| Program template | Name, then mesos → weeks (deload flag) → training days → slots |
| Slot | Role (main / secondary / tertiary), progression method ID and its parameters, optional superset group |
| Program instance | Template, status (active / finished / abandoned), cursor |
| Slot assignment | Slot, exercise, starting weight, the position it applies from (a swap ends one assignment and starts the next) |
| Session log | Position in the instance (meso, week, day), status (completed / skipped), date |
| Exercise log | Slot assignment, status (done / skipped), optional note (S7) |
| Set log | Set number, weight, reps, and the target it was logged against |
| Bodyweight entry | Date, weight |

Logs can be edited but not deleted (S6). Supersets (P6) are a grouping on slots. They affect display order and nothing else.

## 4. Progression engine

### 4.1 Replay
For the active instance, the engine:
1. Builds the instance's ordered positions from the template.
2. For each slot assignment, starts the method's state from the starting weight.
3. Steps through the logged positions in order, passing each exercise's outcome to its method. Skipped weeks, sessions and exercises pass nothing, so the state is unchanged.
4. Asks each method for the targets at the next *n* positions.

It runs on every read of upcoming sessions and after every write. At this size (one instance, about 48 sessions) replaying everything takes milliseconds, so the MVP has no caching or snapshots. That can be added later behind the same interface if N7 needs it.

### 4.2 Method plugin contract
Each method supplies, in its own terms:
- **Initial state** from the slot parameters and a starting weight
- **Targets** for a position: sets, reps or rep range, AMRAP flags, raw load. The position says the week within the meso and whether it's a deload, so each method defines its own deload
- **Update** from a logged outcome (e.g. a 5/3/1 TM drop after an AMRAP miss, or a double-progression increase)
- **Boundary hooks** for the end of a week and the end of a meso. 5/3/1 doesn't need them (its TM changes after each session), but other methods might

The MVP ships `five-three-one` and `double-progression`. The rules still to be decided (R4, R5, the double-progression deload) live inside the double-progression method and don't affect this contract.

### 4.3 Calculation pipeline
```
method target (raw total load)
  → load resolution: bodyweight-plus? subtract latest bodyweight → added weight,
                     at bodyweight (R10), or assistance needed (R11)
  → rounding: nearest increment for the exercise (R6)
  → shown to the user
```
Raw values are kept on the server (R6). For past positions, "latest bodyweight" means the latest entry on or before that session's date, so replays are repeatable. For upcoming positions it means the latest entry. With no bodyweight recorded, bodyweight-plus targets come back as "bodyweight needed" and the app asks for it (R12).

## 5. Offline and sync
```mermaid
sequenceDiagram
    participant UI
    participant Local as Local SQLite + outbox
    participant Sync
    participant API

    Note over Sync,API: online
    Sync->>API: GET next sessions (count=2)
    API-->>Sync: targets, each tagged with slot assignment + bodyweight dependency
    Sync->>Local: cache targets
    Note over UI,Local: offline
    UI->>Local: log sets (client UUIDs) + outbox entries
    Local-->>UI: cached targets, "may change" where affected
    Note over Sync,API: signal returns
    Sync->>API: PUT each outbox item in order (idempotent)
    API-->>Sync: 200/201
    Sync->>API: GET next sessions (count=2)
    API-->>Sync: fresh targets
    Sync->>Local: replace cache, clear outbox and flags
```

- **What the phone holds:** the active instance's structure (days, slots, assignments), exercises, bodyweight entries, logs, and the server's targets for the next one or two sessions (N1).
- **Writes:** saved locally with client-generated UUIDs, plus an outbox entry (D8, D9). The outbox is drained in order when signal returns, on app start and after each write while online, retrying with backoff.
- **Prefetch:** every successful sync replaces the cached targets with the server's targets for the next one or two sessions.
- **"May change" flags:** the server tags each target with its slot assignment and whether it depends on bodyweight. A cached target is flagged when there's an unsynced change that could affect it:
  - a logged, skipped or edited exercise for the same slot assignment
  - a swap in that slot
  - a new bodyweight entry, for bodyweight-plus targets only

  Progression state belongs to the slot assignment (D11), so this rule catches every change that matters without the phone knowing any progression rules. Flagged targets are still shown and prefilled (S3). They're replaced at the next sync.
- **Beyond the prefetch:** if more sessions are logged offline than were prefetched, the phone still shows the exercises and sets from the instance structure, but without targets until it syncs.
- **Conflicts:** one user on one device, so the last write wins on log data. Targets only ever come from the server (D3).
- **First use:** the phone needs one sync before it can show targets (e.g. after a fresh install).

## 6. Backend
- **Layout:** package by feature (`exercise`, `program`, `instance`, `bodyweight`, `history`), plus `progression` (the pure engine from D2) and `sync`. Controllers → application services → domain → repositories. The domain and engine don't depend on Spring.
- **Persistence:** PostgreSQL with Flyway migrations. The access technology (JPA vs jOOQ) is left to the backend detailed design.
- **Seeding:** a program seed file (JSON or YAML) is validated and loaded on startup or by a command, through the template service (D5).
- **API:** `/api/v1`, JSON, errors as RFC 9457 Problem Details (N2). The main resources:

| Resource | Purpose |
|---|---|
| `GET /programs` | Seeded templates (read-only in the MVP) |
| `POST /instances` | Start an instance with chosen exercises and starting weights (P3) |
| `GET /instances/active` | Active instance, cursor and assignments (the sync pull) |
| `GET /instances/active/sessions/next?count=n` | Upcoming sessions with rounded targets (S1, N1) |
| `PUT /sessions/{id}`, `PUT /sessions/{id}/exercises/{id}`, `PUT /sets/{id}` | Idempotent logging and editing (S3–S6) |
| `POST /instances/active/swaps` | Swap the exercise in a slot (E3) |
| `GET /exercises` | List exercises |
| `PUT /exercises/{id}` | Add or edit an exercise, including its parent link (E1, E2) |
| `GET /exercises/{id}/history` | History for one exercise (E4) |
| `GET /bodyweights` | List bodyweight entries |
| `PUT /bodyweights/{id}` | Record or edit a bodyweight entry (E5) |

- **Security:** a single API key in a request header, checked by a filter. HTTPS at the reverse proxy. PostgreSQL not published outside the Docker network (N3).

## 7. App
- **Stack:** bare React Native, TypeScript, Android only. The choices of local database library, navigation and state management are left to the frontend detailed design.
- **Layers:** screens → app services → local repository (SQLite) ← sync engine → API client. The app has no progression logic (D3).
- **Main screens:** Next session / logging, Start program (starting weights), Exercises, Exercise history, Bodyweight.
- **Distribution:** a signed release APK built in CI and sideloaded.

## 8. Deployment and CI
- **VPS:** Docker Compose with `proxy`, `api` and `postgres`. Only the proxy exposes ports (80/443). Backups are handled outside this design (N4).
- **CI (GitHub Actions, every push):** backend tests (unit, engine simulation, integration against PostgreSQL via Testcontainers), app checks (type check, lint, Jest), and a build of the API image and APK (N5).
- **Release:** on `main`, push the API image to a registry and deploy with `docker compose pull && docker compose up -d` on the VPS.
- **Repository:** one repo containing the backend, the app, deployment config and docs.

## 9. Testing strategy
| Level | What | Where |
|---|---|---|
| Engine simulation | The 12-week simulation and the weeks 1–4 hand calculation | Backend |
| Unit | Methods, load resolution, rounding | Backend |
| Unit | Outbox, sync and "may change" flags | App (Jest) |
| Integration | API endpoints against real PostgreSQL | Backend (Testcontainers) |
| Manual acceptance | Log a full session in airplane mode, then sync | Phone |

## 10. Requirement coverage
| Requirements | Covered by |
|---|---|
| P1, P5, P7, P8 | D5, template model (§3) |
| P2, N6 | D4, method contract (§4.2) |
| P3, P4, P9 | D6, `POST /instances` |
| P6 | Superset group on slots (§3) |
| S1, S4 | Engine targets + `sessions/next` |
| S2, S5 | D7 cursor, skip handling (§4.1) |
| S3, S6, S7 | Logging endpoints, local-first writes (D8) |
| R1, R2, R3, R7 | D1 replay, methods |
| R4, R5 | Inside the double-progression method (rules to be decided) |
| R6, R8–R12 | Pipeline (§4.3) |
| E1–E5 | Exercise, history and bodyweight resources |
| N1 | D3, D8, D9, §5 |
| N2, N3 | §6 |
| N5 | §8, §9 |
| N7 | Local-first reads, cheap replay |

## 11. Left to detailed design
- Backend: persistence technology, seed file format, exact API schemas, how replay results are cached if needed
- App: local database library, navigation, state management, sync scheduling details
- Progression rules: R4, R5, and the double-progression deload
