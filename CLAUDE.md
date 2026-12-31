# Cadarn
A personal gym tracker that tells me what to lift each session and works out progression automatically. Backend: Java 25, Spring Boot 4, Maven, jOOQ, MariaDB. App: bare React Native (Android).

## Docs
Read these before design or code work:
- `docs/scope-and-requirements.md`: requirement IDs (P, S, R, E, N)
- `docs/high-level-design.md`: decisions D1–D11
- `docs/backend-design.md`: modules, schema, engine, API

Conventions: whole-number IDs (R4, never R3a). No design in the requirements doc. Detail belongs in the detailed design docs, not the high-level one.

## Layout
- `backend/`: Spring Boot API. Build and test with `./mvnw verify` from `backend/`
- `docs/`: Markdown design docs (Mermaid allowed)
- `.github/workflows/`: CI

## Git
- **`main`** always builds and passes CI. Never push to it directly or force-push it.
- **Branches:** short-lived, from `main`, named `type/short-description`, e.g. `feat/progression-engine`.
- **Commits:** [Conventional Commits](https://www.conventionalcommits.org): `type(scope): summary`, imperative, lower case, ≤ 72 characters. Add a body explaining why when it isn't obvious.
  - Types: `feat` (new behaviour), `fix`, `docs`, `test`, `chore` (build, CI, dependencies, refactors)
  - Scopes: `backend`, `app`, `docs`, `ci`
- **PRs:** one focused change each. The title follows the commit format, because it becomes the squash commit. The description says what and why, with requirement IDs (e.g. R2). Squash merge once CI passes, then delete the branch.
- **Never commit** secrets, `.env` files or build output.
- Claude doesn't commit, push or open PRs unless asked.

## Working here
- I write the code. Give instructions and explanations; don't implement or scaffold unless asked.
- Follow standard industry practice. No shortcuts because it's a solo project.
- Work through branches and PRs. CI runs on PRs and pushes to `main`.
- Keep replies concise.
