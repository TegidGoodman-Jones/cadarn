# Backend Design
**Purpose:** how the Spring Boot backend is built: its modules, database schema, progression engine, services and API. It details the backend parts of *Cadarn - High Level Design*. Decision IDs (D1–D11) refer to that doc, requirement IDs (P1, R2, N1…) to *Cadarn - Scope & Requirements*.

## 1. Scope
**Covered:** the API service, its MariaDB schema and migrations, the progression engine, the seed loader, security and configuration, and the backend tests.

**Not covered:**
- The app and its sync engine (frontend design)
- The VPS, reverse proxy, CI pipeline and backups (high-level design §8)
- The progression rules still to be decided (R4, R5, the double-progression deload). This design leaves room for them inside the double-progression method

## 2. Modules
**Build:** one Maven project in `backend/`, Java 25, Spring Boot 4.

### 2.1 Feature packages
The code is packaged by feature (high-level design §6):

| Package       | Contents                                                                                   |
| ------------- | ------------------------------------------------------------------------------------------ |
| `progression` | The pure engine (D2): replay, the method interface, the two methods, load resolution, rounding |
| `program`     | Program templates and the seed loader (D5)                                                 |
| `exercise`    | Exercises and their parent links (E1, E2)                                                  |
| `instance`    | Program instances, slot assignments, the cursor and swaps (D6, D7, D11)                    |
| `session`     | Session, exercise and set logs, and the upcoming sessions with their targets (S1–S7)       |
| `bodyweight`  | Bodyweight entries (E5)                                                                    |
| `history`     | Read-only history per exercise (E4)                                                        |
| `common`      | API key filter, error handling, clock and other shared plumbing                            |

Each feature package (all but `progression` and `common`) has the same four layers:

| Layer         | Contents                                                                                   |
| ------------- | ------------------------------------------------------------------------------------------ |
| `api`         | Controllers and request/response records. Domain objects never appear in JSON              |
| `application` | Services, one method per use case. Transactions start here                                 |
| `domain`      | Entities, value objects and repository interfaces. Plain Java                              |
| `persistence` | Repository implementations                                                                 |

### 2.2 Dependency rules
Which packages each package may use:

| Package       | Uses                                                     |
| ------------- | -------------------------------------------------------- |
| `progression` | Nothing (JDK only)                                       |
| `exercise`    | Nothing                                                  |
| `bodyweight`  | Nothing                                                  |
| `program`     | `progression` (to check each slot's method exists)       |
| `instance`    | `program`, `exercise`                                    |
| `session`     | `instance`, `bodyweight`, `progression`                  |
| `history`     | `session`, `exercise`                                    |

1. `progression` uses only the JDK.
2. `domain` packages use only the JDK, `progression` and other features' `domain` packages: no Spring, no persistence library.
3. Within a feature, `api → application → domain ← persistence`. Controllers never call repositories.
4. One feature uses another only through its `application` services or `domain` types, never its `api` or `persistence`.
5. Features don't depend on each other in cycles (table above).

ArchUnit tests check these rules on every build (N5).

### 2.3 Cross-cutting conventions
- **Time:** services get the current date from an injected `Clock`, so tests can fix it.
- **Mapping:** `api` records ↔ domain objects in the `api` layer, rows ↔ domain objects in `persistence`. No shared "entity" class crosses layers.
- **Validation:** Bean Validation on request records for shape (required, ranges). Domain rules (e.g. only one active instance, P4) are checked in services and domain objects.

## 3. Database schema
**Conventions**
- MariaDB 11.8 (LTS), InnoDB, `utf8mb4`. Tests use the same image (Testcontainers).
- Flyway migrations in `src/main/resources/db/migration`. A migration never changes once it's on `main`. jOOQ classes are generated from the migrations at build time.
- `snake_case` names, singular table names.
- Primary keys are native `UUID`. The phone generates the IDs of what it creates (D9); the server generates the rest.
- Weights in kg as `DECIMAL(6,2)`, percentages as `DECIMAL(5,2)`.
- Enums are `VARCHAR` with a `CHECK` constraint, mapped to Java enums.
- Foreign keys everywhere, with no cascading deletes. The API's database user has no `DELETE` on log tables (S6).
- Progression state (TMs, working weights, targets) is never stored (D1).

### 3.1 Exercises and bodyweight
| Table              | Columns                                                                                                                                                | Constraints                                                       |
| ------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------ | ----------------------------------------------------------------- |
| `exercise`         | `id`, `name`, `rounding_increment`, `load_type` (external / bodyweight_plus / bodyweight_only), `show_assistance` (R11), `parent_id` (E2) | `name` unique; `rounding_increment` > 0; `parent_id` → `exercise` |
| `bodyweight_entry` | `id`, `date`, `weight`, `recorded_at`                                                                                                                  | The latest entry is the highest (`date`, `recorded_at`)           |

### 3.2 Program templates
Every week of a template has the same training days and slots. Mesos only set how many weeks there are, and the last week of each is the deload (P5), so weeks aren't stored. A slot is therefore the same slot in every week, which lets its progression state carry through the whole program (D11).

| Table                       | Columns                                                                              | Constraints                                          |
| --------------------------- | ------------------------------------------------------------------------------------ | ---------------------------------------------------- |
| `program_template`          | `id`, `name`                                                                         | `name` unique                                        |
| `mesocycle`                 | `id`, `template_id`, `position`, `week_count`                                        | Unique (`template_id`, `position`); `week_count` ≥ 2 |
| `training_day`              | `id`, `template_id`, `position`, `name`                                              | Unique (`template_id`, `position`)                   |
| `slot`                      | `id`, `training_day_id`, `position`, `name`, `role`, `method`, `rep_scheme_id`, `superset_group` (P6) | Unique (`training_day_id`, `position`); `rep_scheme_id` required for double progression |
| `rep_scheme`                | `id`, `template_id`, `name`, `sets`, `rep_min`, `rep_max`                            | Unique (`template_id`, `name`); 1 ≤ `rep_min` ≤ `rep_max` |
| `tm_change`                 | `template_id`, `rep_difference`, `percent_change`                                    | Primary key (`template_id`, `rep_difference`)        |

Parameters belong to the template, not to a method, so any method can use them:
- `rep_scheme`: a named set and rep range, e.g. "3×8–12", shared by the slots that use it. Double progression uses it.
- `tm_change`: how much the TM changes for each rep the AMRAP set beat or missed its target by (R2). 5/3/1 uses it.

5/3/1's sets and deload sets are fixed in the method's code (§4). The template service checks that each slot has what its method needs (§5).

### 3.3 Instances and logs
A position is (meso, week, day), numbered from 1.

| Table              | Columns                                                                                                                                   | Constraints                                                                           |
| ------------------ | ----------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------- |
| `program_instance` | `id`, `template_id`, `status` (active / finished / abandoned), `started_on`, cursor (`cursor_meso`, `cursor_week`, `cursor_day`)          | At most one active (P4): a unique generated column that is 1 when active, else `NULL` |
| `slot_assignment`  | `id`, `instance_id`, `slot_id`, `exercise_id`, `starting_weight`, from position (`from_meso`, `from_week`, `from_day`)                    | Unique (`instance_id`, `slot_id`, from position)                                      |
| `session_log`      | `id`, `instance_id`, position (`meso`, `week`, `day`), `status` (in progress / completed / skipped), `date`                               | Unique (`instance_id`, position)                                                      |
| `exercise_log`     | `id`, `session_log_id`, `slot_assignment_id`, `status` (done / skipped), `note` (S7)                                                      | Unique (`session_log_id`, `slot_assignment_id`)                                       |
| `set_log`          | `id`, `exercise_log_id`, `set_number`, `weight`, `reps`, the target (`target_weight`, `target_rep_min`, `target_rep_max`, `target_amrap`) | Unique (`exercise_log_id`, `set_number`)                                              |

- `starting_weight` is the TM for 5/3/1 and the working weight for double progression.
- An assignment applies from its position until the next assignment for the same slot (D11). A swap adds one at the cursor.
- `set_log.weight` is the added weight for bodyweight-plus exercises (R8), negative for assistance (R11).

## 4. Progression engine
The `progression` package: plain Java records and classes, with no Spring, database or HTTP (D2). Weights are `BigDecimal` and only rounded at the end (R6).

### 4.1 Inputs and outputs
`Engine.run(input, count)` takes:
- **Structure:** mesos (week counts), training days and slots, each slot with its method, rep scheme, and the template's TM change table
- **Assignments:** for each slot assignment, its exercise (rounding increment, load type, assistance preference), starting weight and from position
- **Logs:** session logs in position order, with their exercise and set logs
- **Bodyweights** and the instance's **cursor**

It returns the next `count` sessions from the cursor (fewer near the end of the program). Each exercise in a session has its slot assignment ID, whether it depends on bodyweight (for the app's "may change" flags, high-level design §5), and its sets: reps or rep range, AMRAP flag, raw load and the displayed load (§4.5). An exercise can also be marked ready to progress (R5).

### 4.2 Replay
1. List the template's positions in order. Each one knows its week within the meso and whether it's the deload (the last week of the meso).
2. Start each assignment's state from its starting weight when its from position is reached.
3. For each completed session, pass each done exercise's outcome to its method. Skipped sessions and exercises pass nothing (R2). A set missing from a done exercise counts as 0 reps, until it's logged (R7).
4. Ask each method for the targets at the next `count` positions.

Methods react to logged reps, not logged weights, so the state never depends on bodyweight. Bodyweight only affects the displayed load of upcoming sessions. Editing a past log changes the next replay, which is all R7 needs.

### 4.3 Method interface
```java
public interface ProgressionMethod<S extends MethodState> {
    MethodId id();
    S initialState(BigDecimal startingWeight);
    List<SetTarget> targets(S state, SlotContext slot, Week week);
    S update(S state, SlotContext slot, Week week, ExerciseOutcome outcome);
}
```
- `SlotContext`: the slot's rep scheme, the template's TM change table and the exercise's rounding increment
- `Week`: week within the meso and whether it's the deload
- `ExerciseOutcome`: the reps logged for each set

Methods are registered by `MethodId` in a `MethodRegistry`. A new method is a new class and a registry entry (N6). The high-level design's week and meso boundary hooks are left out until a method needs them.

### 4.4 Methods
**5/3/1** (state: the TM, which starts at the starting weight)
- Working weeks cycle through the three weeks below, so a meso can have any number of working weeks. The deload uses its own sets:

| Week | Sets (% of TM × reps) |
|---|---|
| 1 | 65 × 5, 75 × 5, 85 × 5+ |
| 2 | 70 × 3, 80 × 3, 90 × 3+ |
| 3 | 75 × 5, 85 × 3, 95 × 1+ |
| Deload | 40 × 5, 50 × 5, 60 × 5 |

- After a working-week session, compare the AMRAP reps with the target, look the difference up in the TM change table and change the TM by that percentage. Beyond the table's range, its nearest end row applies. Deloads don't change the TM (R2).

**Double progression** (state: the working weight, the best total reps at that weight, and the number of sessions in a row without beating it)
- Targets: the rep scheme's sets, all at the working weight, shown as the rep range (R3).
- After a session where every set reached the top of the range, add one rounding increment.
- After 3 sessions in a row without beating the best total reps, drop the working weight by 10% (R4).
- A new working weight resets the best total and the count.
- Deload: the same weight, half the sets (rounded up), at the bottom of the range. Deload sessions don't update the state (R3).
- Bodyweight-only exercises have no weight to change: once every set reaches the top of the range, the exercise is marked ready to progress instead, and the stall rule doesn't apply (R5).

### 4.5 Load resolution and rounding
Each set's raw load is a total, bodyweight included for bodyweight-plus exercises (R9). It's turned into what's shown (D10):

| Load type                                        | Shown                                                                                         |
| ------------------------------------------------ | --------------------------------------------------------------------------------------------- |
| External                                         | The raw load, rounded to the exercise's increment                                             |
| Bodyweight-plus, raw load above bodyweight       | Added weight: raw load − latest bodyweight, rounded                                           |
| Bodyweight-plus, raw load at or below bodyweight | "Bodyweight" (R10), or the assistance needed, rounded, if the exercise shows assistance (R11) |
| Bodyweight-plus, no bodyweight recorded          | "Bodyweight needed" (R12)                                                                     |
| Bodyweight-only                                  | No load, only the reps                                                                        |

Rounding is to the nearest increment, with halves rounding up. An added weight that rounds to 0 shows as "Bodyweight".

## 5. Application services
One service per feature, one public method per use case. Each method is one transaction.

### 5.1 Use cases
| Service                  | Use case                       | Rules                                                                                                                                                                           |
| ------------------------ | ------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `ExerciseService`        | Save an exercise (E1, E2)      | Name unique. A parent can't be the exercise itself or one of its variations                                                                                                     |
| `BodyweightService`      | Save a bodyweight entry (E5)   | Weight > 0                                                                                                                                                                      |
| `ProgramTemplateService` | Create a template (P8)         | Positions run 1, 2, 3… with no gaps. Double-progression slots have a rep scheme. A template with 5/3/1 slots has a TM change table with no gaps in its rep differences          |
|                          | List and get templates         |                                                                                                                                                                                 |
| `InstanceService`        | Start an instance (P3, P4, P9) | No other active instance. Every slot gets an exercise and a starting weight. Assignments start at (1, 1, 1), and so does the cursor                                             |
|                          | Swap a slot's exercise (E3)    | Adds an assignment at the cursor. A second swap before that session replaces it                                                                                                 |
|                          | Get the active instance        |                                                                                                                                                                                 |
|                          | Abandon an instance (P9)       | Only the active instance. Its logs are kept |
| `SessionService`         | Save a session log (S5, S6)    | A new session must be at the cursor (S2). When a session becomes completed or skipped, the cursor moves to the next position. After the last position, the instance is finished |
|                          | Save an exercise log (S5, S7)  | Its slot assignment belongs to the session's training day and applies at the session's position                                                                                 |
|                          | Save a set log (S3, S6)        | Its set number is within the target's sets                                                                                                                                      |
|                          | Get the next sessions (S1, N1) | Loads the template, assignments, logs and bodyweights, runs the engine (§4) and returns its result                                                                              |
| `HistoryService`         | Get an exercise's history (E4) | Every done exercise log for the exercise across all instances, with its date and sets                                                                                           |

### 5.2 Writes
- **Save means create or update:** every save takes the client's ID and is one `INSERT … ON DUPLICATE KEY UPDATE`. Repeating it gives the same result (D9), and it reports whether the row was new.
- **In-progress sessions:** the phone may sync while a session is still being logged. A session is saved as in progress, and the replay and cursor ignore it until it's completed or skipped.
- **Cursor:** writes that can move the cursor lock the instance row (`SELECT … FOR UPDATE`).
- **Errors:** services throw `NotFoundException`, `ConflictException` (e.g. a second active instance, or a session not at the cursor) or `ValidationException`. The API maps them to status codes (§6).

## 6. API
### 6.1 Conventions
- **Base path** `/api/v1`. JSON with `camelCase` fields, dates as ISO 8601 (`2026-12-30`), IDs as UUID strings, weights in kg as numbers.
- **Writes:** `PUT /{resource}/{id}` with the client's ID creates or updates (D9). It returns `201 Created` if new, `200 OK` if updated, with the saved resource as the body. `POST` creates a resource whose ID the server assigns (an instance, a slot assignment) and returns `201 Created` with a `Location` header.
- **Responses never include raw loads**, only rounded ones (R6).
- **OpenAPI:** springdoc generates the spec from the controllers. The app's API client can be generated from it.

### 6.2 Errors
Errors are RFC 9457 Problem Details (`application/problem+json`, Spring's `ProblemDetail`), with an `errors` list for field errors.

| Status | When |
|---|---|
| 400 | Malformed JSON or failed validation (`ValidationException`, Bean Validation) |
| 401 | Missing or wrong API key (§8) |
| 404 | Unknown ID, or no active instance (`NotFoundException`) |
| 409 | A rule about current state is broken, e.g. a second active instance or a session not at the cursor (`ConflictException`) |

### 6.3 Endpoints
| Endpoint | Purpose |
|---|---|
| `GET /program-templates`, `GET /program-templates/{id}` | Templates with their structure. Read-only in the MVP (P8) |
| `POST /instances` | Start an instance: template ID and, per slot, an exercise and a starting weight (P3) |
| `PATCH /instances/{id}` | Abandon an instance: `{ "status": "abandoned" }` (P9) |
| `GET /instances/active` | The active instance (an alias for its ID): cursor, training days, slots (with superset groups) and assignments |
| `GET /sessions?instanceId={id}` | An instance's logged sessions with their exercise and set logs |
| `GET /instances/{id}/upcoming-sessions?count=n` | The next sessions with targets, `count` 1–5, default 2 (S1, N1) |
| `POST /instances/{id}/slot-assignments` | Swap a slot's exercise by creating an assignment from the cursor: slot ID, exercise ID, starting weight (E3) |
| `PUT /sessions/{id}` | Save a session log: instance, position, status, date (S2, S5, S6) |
| `PUT /exercise-logs/{id}` | Save an exercise log: session, slot assignment, status, note (S5, S7) |
| `PUT /set-logs/{id}` | Save a set log: exercise log, set number, weight, reps, target (S3, S6) |
| `GET /exercises`, `PUT /exercises/{id}` | List, add or edit exercises (E1, E2) |
| `GET /exercises/{id}/history` | An exercise's history (E4) |
| `GET /bodyweights`, `PUT /bodyweights/{id}` | List, record or edit bodyweight entries (E5) |

Logs use flat paths: the parent is a field in the body, so every save is a `PUT` to one ID.

### 6.4 Upcoming sessions
The response the app depends on most:
```json
{
  "sessions": [{
    "position": { "meso": 1, "week": 2, "day": 1 },
    "deload": false,
    "exercises": [{
      "slotAssignmentId": "…",
      "exerciseId": "…",
      "dependsOnBodyweight": false,
      "readyToProgress": false,
      "sets": [
        { "setNumber": 1, "repMin": 3, "repMax": 3, "amrap": false,
          "load": { "type": "weight", "kg": 70.0 } }
      ]
    }]
  }]
}
```
`load.type` is one of:
- `weight`: an external load
- `added`: added weight on top of bodyweight
- `bodyweight`: bodyweight only (R10)
- `assistance`: the assistance needed (R11)
- `bodyweightNeeded`: no bodyweight recorded yet (R12)
- `none`: a bodyweight-only exercise

All but the last three have `kg`.

## 7. Seeding
The seed loads my exercises and the first few program templates. The program file format is kept for later, when a program file (e.g. generated by Claude) can be uploaded in the app.

- **Files:** JSON in `src/main/resources/seed/`: one `exercises.json`, and one file per template in `programs/`.
- **Format:** a program file is the same shape as the template service's input, so a later upload endpoint (`POST /program-templates`) can take it unchanged. A JSON Schema in `seed/schema/` documents it, so a generated file can be checked before use.
- **Loading:** on startup, `ExerciseSeeder` (in `exercise`) runs first, then `ProgramSeeder` (in `program`). They parse the files and call `ExerciseService` and `ProgramTemplateService` (§5), which do all the validation. An exercise or template whose name already exists is skipped, so seeded data never changes. A changed program is seeded under a new name.

```json
{
  "name": "5/3/1 12 weeks",
  "mesocycles": [4, 4, 4],
  "repSchemes": [{ "name": "3x8-12", "sets": 3, "repMin": 8, "repMax": 12 }],
  "tmChange": [{ "repDifference": -1, "percentChange": -2 }],
  "trainingDays": [{
    "name": "Monday",
    "slots": [
      { "name": "Main lift", "role": "main", "method": "five-three-one" },
      { "name": "Row", "role": "secondary", "method": "double-progression", "repScheme": "3x8-12" }
    ]
  }]
}
```
`mesocycles` are week counts; the last week of each is the deload. Exercises are chosen when an instance starts (P3), so program files don't name them.

## 8. Security and configuration
- **API key:** `Authorization: Bearer <key>` on all of `/api/**`, checked by a Spring Security filter. A missing or wrong key gets `401`. No sessions, CSRF or CORS (N3).
- **HTTPS** ends at the reverse proxy. The API trusts its `X-Forwarded-*` headers.
- **Database users:** Flyway migrates as the schema owner. The API's user can't `DELETE` logs (S6).
- **Settings:** environment variables (`CADARN_API_KEY`, `DB_*`, `CADARN_SEED_ENABLED`) bound to a `@ConfigurationProperties` record. Profiles: `dev`, `test`, `prod`.
- **Health:** `/actuator/health`, without a key, for the Docker health check.

## 9. Testing
`mvn verify` runs every test on every push (N5).

| Level             | What                                                                                                   | Tools                            |
| ----------------- | ------------------------------------------------------------------------------------------------------ | -------------------------------- |
| Unit              | Methods, load resolution, rounding, domain rules                                                       | JUnit 5, AssertJ                 |
| Engine simulation | 12 weeks of logs through the engine, and weeks 1–4 against a hand calculation (§6 of the requirements) | JUnit 5                          |
| Architecture      | The dependency rules (§2.2)                                                                            | ArchUnit                         |
| Persistence       | Migrations and repositories against real MariaDB                                                       | Testcontainers                   |
| API               | Endpoints end to end: status codes, Problem Details, retried `PUT`s, the API key                       | Spring Boot test, Testcontainers |
| Seed              | Every seed file loads through the services                                                             | Spring Boot test, Testcontainers |

Expected values in engine tests are worked out by hand, not copied from the 5/3/1 spreadsheet, which rounds the TM at each step.

## 10. Open points
No decisions are open. Later, not MVP:
- `POST /program-templates` to upload a program file (§7)
- Caching replay results, if the next sessions get slower than N7 allows
