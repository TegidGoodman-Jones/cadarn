# Cadarn

[![Backend](https://github.com/TegidGoodman-Jones/cadarn/actions/workflows/backend.yml/badge.svg?branch=main)](https://github.com/TegidGoodman-Jones/cadarn/actions/workflows/backend.yml)

A personal gym tracker that tells me what to lift each session and works out progression automatically. It's built for one user, on an Android phone, in a gym with poor signal. Its first job is a 12-week 5/3/1 program.

**Status:** early development. The progression engine is being built; the API, database and app don't exist yet.

## Design

- **Targets are derived, not stored.** They're recalculated by replaying the training log, so editing a past session corrects everything after it.
- **The progression engine is pure Java**, with no Spring, database or HTTP dependencies.
- **Progression methods are plugins.** 5/3/1 and double progression come first.
- **The app works offline.** It logs to the phone and syncs when there's signal.

## Stack

- **Backend:** Java 25, Spring Boot 4, Maven, with jOOQ and MariaDB planned
- **App (planned):** bare React Native, Android only

## Build and test

You need JDK 25. Maven comes with the wrapper.

```bash
cd backend
./mvnw verify
```

This also checks formatting. To fix it, run `./mvnw spotless:apply`.

## Docs

- [Scope and requirements](docs/scope-and-requirements.md)
- [High-level design](docs/high-level-design.md)
- [Backend design](docs/backend-design.md)

## Licence

[MIT](LICENSE)
