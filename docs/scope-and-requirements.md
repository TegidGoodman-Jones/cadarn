# Scope & Requirements
**Purpose:** a personal gym tracker that tells me what to lift each session and works out progression automatically. First use: a 12-week 5/3/1 program.

## 1. Definitions
| Term                        | Meaning                                                                                                                                      |
| --------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| Program                     | A training plan made of mesocycles, weeks and training days                                                                                  |
| Mesocycle (meso)            | A block of weeks. Progression often steps up at the end of one                                                                               |
| Deload                      | A lighter recovery week                                                                                                                      |
| Slot                        | A place in a training day that holds one exercise, e.g. "Monday main lift" or "Monday deadlift variation". The exercise in it can be changed |
| Progression method          | How targets change based on what I lift, e.g. 5/3/1 or double progression                                                                    |
| Training max (TM)           | The weight that 5/3/1 percentages are calculated from                                                                                        |
| AMRAP set                   | "As many reps as possible": a final set with target reps to meet or beat (the 5 in "5+")                                                     |
| Superset                    | Two exercises done alternately, set by set                                                                                                   |
| Main / secondary / tertiary | How important an exercise is in the program. This doesn't decide its progression method                                                      |
| Bodyweight-plus exercise    | An exercise where the load is my bodyweight plus any added weight, e.g. weighted pull-ups                                                    |

## 2. Scope
**In (MVP)**
- Run one program at a time
- Programs loaded from a seed
- Choose starting weights for a program in the app
- 5/3/1 and double-progression methods
- Log sets on my phone, including offline
- Add and edit exercises in the app
- Swap an exercise mid-program
- View history per exercise
- Record bodyweight

**Out (later)**
- Creating or editing program structures in the app (see P8)
- Rest timer
- Weekly report in my Obsidian vault
- Logging other activities
- RTF progression, importing
- Charts
- Superset suggestions based on equipment

## 3. Constraints
- One user (me), on an Android phone, in a gym with potentially poor signal
- Backend: Java, Spring Boot, REST API
- App: bare React Native (no Expo), Android only
- Hosting: my VPS, using Docker
- Portfolio project: clean structure and tests matter

## 4. Functional requirements

### Programs
| ID | Requirement |
|---|---|
| P1 | I can run a program structured into mesocycles, weeks and training days |
| P2 | Each slot uses a progression method, chosen per slot, whether the exercise is a main, secondary or tertiary |
| P3 | I start a program by choosing an exercise and a starting weight for each slot |
| P4 | Only one program is active at a time |
| P5 | Any week can be a deload. In a deload week, every slot deloads |
| P6 | Two or more slots can be done as a superset |
| P7 | A new program that uses supported progression methods needs no code changes |
| P8 | The backend is built so the app can later create and edit programs: weeks per mesocycle, training days per week, slots per training day, and the exercise and progression method in each slot. In the MVP, programs come from a seed |
| P9 | When a program ends, I start a new one. Its starting weights are chosen again (P3) |

### Sessions
| ID | Requirement |
|---|---|
| S1 | The app shows the next session: each exercise, with weight and reps for every set |
| S2 | Sessions follow program order, not the calendar, so a missed day doesn't skip a session |
| S3 | I log weight and reps for each set, prefilled with the target |
| S4 | AMRAP sets show the target reps to meet or beat |
| S5 | I can mark a session completed or skipped, and skip individual exercises within a session |
| S6 | I can edit a logged set or session afterwards. Logged sets and sessions can't be deleted |
| S7 | I can add an optional note to each exercise in a session |

### Progression
| ID  | Requirement                                                                                                                                                                                                                                                                                                                                                                                                           |
| --- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| R1  | Target weights are calculated from logged history, never entered by hand                                                                                                                                                                                                                                                                                                                                              |
| R2  | 5/3/1: three ascending sets at 65-95% of TM, varying by week, with a deload in week 4. After each session, the TM changes by a percentage that depends on how many reps the AMRAP set beat or missed its target by, taken from a table in the program (e.g. -2% if 1 rep short). Deload weeks don't change the TM. A skipped week, session or exercise leaves the TM unchanged: no increase and no drop |
| R3  | Double progression: fixed sets in a rep range, starting at the bottom of the range. The target shown is the rep range. Add one rounding increment once every set reaches the top of the range.                                                                                                                                                                                                                        |
| R4  | Double progression has a decrease rule for when I stall (rule to be decided)                                                                                                                                                                                                                                                                                                                                          |
| R5  | Progression for bodyweight-only exercises with no added weight, e.g. Nordic curls: to be decided                                                                                                                                                                                                                                                                                                                      |
| R6  | Weights round to the nearest increment for each exercise (e.g. 2.5kg barbell, 2kg dumbbell). Raw calculated values are kept in the backend; only rounded weights are shown                                                                                                                                                                                                                                            |
| R7  | Editing past data recalculates everything after it                                                                                                                                                                                                                                                                                                                                                                    |
| R8  | Bodyweight-plus exercises are logged as added weight                                                                                                                                                                                                                                                                                                                                                                  |
| R9  | For bodyweight-plus exercises, the TM is the total (bodyweight plus added weight), and percentage targets are calculated on that total, using my latest recorded bodyweight                                                                                                                                                                                                                                           |
| R10 | If a set's target weight is less than my bodyweight, the app tells me to do it at bodyweight, with no added weight                                                                                                                                                                                                                                                                                                    |
| R11 | For each exercise, I can choose to see the assistance I'd need to hit the target weight instead (e.g. "use 7.5kg of assistance"), for a band or an assisted machine                                                                                                                                                                                                                                                   |
| R12 | If I haven't recorded a bodyweight, the app asks for it before showing targets for bodyweight-plus exercises                                                                                                                                                                                                                                                                                                          |

### Exercises and history
| ID  | Requirement                                                                                         |
| --- | --------------------------------------------------------------------------------------------------- |
| E1  | I can add and edit exercises in the app: name, equipment, rounding increment                       |
| E2  | I can link a variation to a parent lift (e.g. paused squat to squat), and change or remove the link. The link is for display only and doesn't affect progression |
| E3  | Swapping an exercise keeps its place in the program (e.g. it deloads when every other slot does). The new exercise gets a new starting weight. The old exercise keeps its earlier history |
| E4  | History per exercise: date, plus weight and reps for each set                                       |
| E5  | Bodyweight recorded by date                                                                         |

## 5. Non-functional requirements
| ID | Area | Requirement |
|---|---|---|
| N1 | Offline | Logging works with no signal. The next one or two sessions are prefetched so they can be shown offline. Changes sync automatically once back online, with no duplicates |
| N2 | API | RESTful JSON, with standard status codes and error format |
| N3 | Security | HTTPS and an API key; the database is not exposed publicly |
| N4 | Data | Backed up weekly (covered) |
| N5 | Testing | Automated tests, run on every push with GitHub Actions |
| N6 | Extensibility | Adding a new progression method doesn't require changing existing ones |
| N7 | Performance | Feels responsive on mobile data (aim: next session loads in about a second) |

## 6. MVP is done when
- I can log a full session in airplane mode and it syncs afterwards
- A test simulates all 12 weeks and gets the right weights
- Weeks 1-4 match a hand calculation of 5/3/1
- The API runs on the VPS, with backups
