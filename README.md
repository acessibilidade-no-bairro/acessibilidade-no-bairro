# Acessibilidade no Bairro

> **Draft.** Items marked as **TBD**, **to be confirmed**, or **provisional** may still change. For now, only the front-end home page and the back-end skeleton exist.

## The Problem

People with disabilities do not know which places are accessible. The practical question is: **"Will I be able to enter and use this place before leaving home?"**

**Target audience:** people with reduced mobility and their families.

## The Proposal

A collaborative neighborhood map with ratings for ramps, restrooms, and access. Information is detailed by criterion rather than a single overall score.

References to study: Wheelmap and OpenStreetMap's `wheelchair` tag.

## MVP Scope (30 days)

### In Scope
- Map and list of places
- User registration and login
- Place registration
- Ratings by criterion
- Filters by category and criterion

### Out of Scope
- Photos
- Accessible routes
- Native app
- Moderation panel

## Functional Requirements

| ID | Requirement |
|---|---|
| RF01 | View places on the map and in a list, without logging in |
| RF02 | Create an account and sign in |
| RF03 | Register a place (name, category, map point) |
| RF04 | Rate entrance/ramp, restroom, and interior circulation, with a comment |
| RF05 | View place details, with a summary of ratings |
| RF06 | Filter by category and criterion |
| RF07 | Edit or delete your own rating |

## Business Rules

- **RN01:** each criterion accepts **yes**, **partial**, **no**, or **don't know**.
- **RN02:** each user has at most one rating per place.
- **RN03:** only authenticated users can register places and submit ratings.
- **RN04:** only the author can edit or delete their rating.
- **RN05:** the visit date is displayed, because a place's accessibility can change.

## Non-Functional Requirements

- **Accessibility:** WCAG 2.2 AA target, with keyboard and screen reader support, adequate contrast, and no state indicated by color alone.
- **Privacy:** do not store what disability a person has. It is health data, a special category under GDPR.
- **Responsiveness:** work well on mobile devices.
- **Cost:** use free options only.
- **Quality:** automated tests, including failure paths.

## Technologies (proposed, to be confirmed)

| Layer | Technology | Reason |
|---|---|---|
| Back-end | Java 21, Spring Boot, Spring Security | Solid foundation for REST API and authentication |
| Database | PostgreSQL, Flyway | Relational database with versioned schema |
| Front-end | React, TypeScript | Typing and reusable components |
| Map | Leaflet, OpenStreetMap | Free and keyless; requires attribution and compliance with the tile usage policy |
| Tests | JUnit 5, Mockito, Testcontainers | Unit tests and tests against a real PostgreSQL instance |
| Environment & API | Docker Compose, springdoc (OpenAPI) | Consistent environment for the team and documented contract |

## Hosting (to be discussed)

It has not yet been decided whether the project will be hosted. Topic for the meeting on **Monday, 12/14, at 18:30 (Brasília time)**.

| Part | Initial Option | Free-tier Caveat |
|---|---|---|
| Front-end | Vercel | The Hobby plan does not deploy a **private** repository from a GitHub organization (reports in the Vercel community) |
| Back-end | Render | The service sleeps after 15 minutes of inactivity and takes about 1 minute to wake up |
| Database | Neon (managed PostgreSQL) | Check current free-tier limits |

### Database
- **Development:** PostgreSQL in a container, with Docker Compose, identical for the entire team.
- **Hosted environment:** PostgreSQL on Neon.
- **Schema:** the same Flyway migrations are applied to both.

To run the back-end with local database settings, copy `backend/.env.example` to `backend/.env` and run the application from the `backend` directory. Docker Compose reads these variables when starting PostgreSQL; the application also accepts `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD` from its environment.

To decide:
- Will we host during the MVP or just run locally at first?
- Will the organization's repository be public or private?

## Team

| Member | Team |
|---|---|
| Nicolas ([@AlmeidaSNicolas](https://github.com/AlmeidaSNicolas)) | full stack |
| [@Gustavomrib](https://github.com/Gustavomrib) | full stack |
| [@EvertonMateus129](https://github.com/EvertonMateus129) | front-end |
| [@joaocastro2](https://github.com/joaocastro2) | Back-end |

Each card has a code (`FE`, `BE`, or `GERAL`) and the team tag. Team members pick up cards for their team and general cards; full-stack members pick up any card. New cards use the repository's issue templates.

## Accelera Dev Requirements

| Item | Status |
|---|---|
| Template | **To be confirmed** |
| Required stack | **To be confirmed** |
| Deliverables and deadlines | No fixed dates. The team is working toward a **1-month** goal |

## Data Model (ERD)

First version, to validate with the team.

```mermaid
erDiagram
    APP_USER ||--o{ PLACE : creates
    APP_USER ||--o{ ASSESSMENT : submits
    PLACE ||--o{ ASSESSMENT : receives
    APP_USER {
        bigint id PK
        varchar name
        varchar email UK
        varchar password_hash
    }
    PLACE {
        bigint id PK
        varchar name
        varchar category
        decimal latitude
        decimal longitude
        bigint created_by_id FK
    }
    ASSESSMENT {
        bigint id PK
        bigint user_id FK
        bigint place_id FK
        varchar entrance
        varchar restroom
        varchar circulation
        varchar comment "optional, max 500 characters"
        date visit_date
    }
```

### Constraints
- `email` is unique regardless of letter case.
- The pair (`user_id`, `place_id`) is unique in `ASSESSMENT` (RN02).
- `entrance`, `restroom`, and `circulation` only accept `YES`, `PARTIAL`, `NO`, or `UNKNOWN` (RN01).
- All fields are required, except `comment`, which is limited to 500 characters.

### Decisions
- **Criteria as columns:** there are three fixed criteria in the MVP, which keeps filtering simpler. If new criteria arise frequently, it will be worth separating them into their own table.
- **Category as text:** the list of categories is still **TBD**.
- **Place summary calculated, not stored:** avoids stale data. The calculation rule, also used in filtering, is **TBD**.

## API Error Format

Errors handled by the API use `ProblemDetail` ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)), with the `application/problem+json` content type.

| Field | Content |
|---|---|
| `status` | HTTP status code |
| `title` | Status name |
| `detail` | Error description |
| `errors` | Only on validation errors: list with `field` and `message` |

Non-existent resource (404):

```json
{
  "status": 404,
  "title": "Not Found",
  "detail": "Place not found"
}
```

Invalid data (400):

```json
{
  "status": 400,
  "title": "Bad Request",
  "detail": "Invalid request content.",
  "errors": [
    { "field": "name", "message": "must not be blank" }
  ]
}
```

The following do **not** yet follow this format: Spring Security 401 and 403 responses and unexpected errors (500).

## Structure

Monorepo: `frontend/` (React and TypeScript, with Vite) and `backend/` (Java 21 and Spring Boot 4, with Maven).

## How to Run

Clone the repository and enter the project directory:

```bash
git clone https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro.git
cd acessibilidade-no-bairro
```

Front-end, with Node 22.22.2+, 24.15+, or 26+:

```bash
cd frontend
npm ci
npm run dev
```

The app opens at http://localhost:5173. To check before a PR: `npm test`, `npm run lint`, and `npm run build`.

Back-end, with JDK 21 and Docker running:

```bash
cd backend
./mvnw spring-boot:run
```

Docker Compose starts PostgreSQL automatically and the API opens at http://localhost:8080. For tests: `./mvnw verify`.

For now, Spring Security blocks all routes. The username is `user` and the password appears in the log.

## Next Steps

1. Present the proposal to the team.
2. Validate requirements and ERD.
3. Confirm template and required stack with Accelera Dev.
4. Define roles, front-end division, categories, and summary rule.
