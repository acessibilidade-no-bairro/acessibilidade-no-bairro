# Product

> **Draft.** Items marked as **TBD** or **to be confirmed** may still change. State on 12/23: the API has sign up, sign in, places (register, list with filters by category and criterion, detail with summary) and assessments (create). The front end has the home page, the map and list of places, place registration with address search and its first assessment, sign in and sign up. The map shows the accessibility of each place, by criterion. Editing and deleting assessments, the filters on the screen and search by place name are not built yet.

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
| RF03 | Register a place (name, category, map point). The person chooses the point by address search or map click and never types coordinates |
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

## Decisions on 12/13

- The name, email and other data of who wrote a rating are never shown.
- Place details can be viewed without logging in.
- Email is unique, ignoring upper and lower case.
- Passwords have at least 8 characters. One too long for the hashing algorithm is rejected with a clear error.
- Comments have at most 500 characters.
- The visit date cannot be in the future. The screen sends the date of the person's own day, and the server accepts up to one day ahead of its own date, so people ahead of UTC are not refused on their own "today". A visit date before 2000-01-01 is refused.

## Place Categories

Decided on 12/15. A place has exactly one category, and the API only accepts these values (the constant is what is stored and sent; the label is for the screen):

| Value | Label | Examples |
|---|---|---|
| `FOOD_AND_DRINK` | Food and drink | restaurant, cafe, bar, bakery |
| `HEALTH` | Health | hospital, health center, pharmacy, clinic |
| `EDUCATION` | Education | school, university, library |
| `SHOPPING` | Shopping | grocery store, shop, mall |
| `PUBLIC_SERVICES` | Public services | city hall, bank, post office, police station |
| `CULTURE_AND_LEISURE` | Culture and leisure | cinema, museum, square, park, gym |
| `TRANSPORT` | Transport | station, bus stop, bus terminal |
| `OTHER` | Other | a place that fits none of the above |

Renaming a value breaks the places already saved with it, so the list stays closed once real places exist. Adding a value is safe.

## Summary Rule

Decided on 12/14:
- Every rating, positive or negative, counts towards the place summary.
- People who have not rated the place (or are not logged in) see the overall estimate.
- People who rated the place see their own answer instead of the estimate.

Calculation, confirmed on 12/18:
- Per criterion: (yes + 0.5 × partial) ÷ (yes + partial + no). "Don't know" is left out.
- The screen shows "X% of answers" together with the number of answers.
- No yes, partial or no answers: "no information" (the API returns the answer count and a null percentage; the front end writes the message). Exactly 50%: "opinions are divided".

Example (entrance): 3 yes, 1 partial, 1 no and 1 don't know give 70%, from 5 answers. Ana, who answered "no", sees "no (your rating)".

Decided on 12/18:
- The filter uses the person's own answer.
- A place counts as accessible in the filter only above 50%. Exactly 50% is "opinions are divided" and does not count.
- Someone who answered "don't know" sees the estimate. The front end may add a note such as "you answered don't know".

Decided on 12/19:
- The place detail lists at most **50** assessments, on purpose, so the screen does not show too much information. The summary still counts all of them.
- Because of the cap, someone whose assessment is older than the 50 newest sees the estimate instead of their own answer. The team accepted this for the MVP.

Decided on 12/23:
- Someone who answered "partial" does not see the place in the filter of that criterion: partial is worth 0.5, and the filter requires more than 50%.

## Non-Functional Requirements

- **Accessibility:** WCAG 2.2 AA target, with keyboard and screen reader support, adequate contrast, and no state indicated by color alone.
- **Privacy:** do not store what disability a person has. It is health data, a special category under GDPR.
- **Responsiveness:** work well on mobile devices.
- **Cost:** use free options only.
- **Quality:** automated tests, including failure paths.

## Technologies

The back end uses Java 21 and Spring Boot 4.2.0. The map uses Leaflet, through react-leaflet.

| Layer | Technology | Reason |
|---|---|---|
| Back-end | Java 21, Spring Boot, Spring Security | Solid foundation for REST API and authentication |
| Database | PostgreSQL, Flyway | Relational database with versioned schema |
| Front-end | React, TypeScript | Typing and reusable components |
| Map | Leaflet, OpenStreetMap | Free and keyless; requires attribution and compliance with the tile usage policy |
| Tests | JUnit 5, Mockito, Testcontainers | Unit tests and tests against a real PostgreSQL instance |
| Environment & API | Docker Compose, springdoc (OpenAPI) | Consistent environment for the team and documented contract |

## Hosting

Decided on 12/15 (GERAL-06): for now the project only runs locally. After the project is finished, the team may evaluate sharing a VPS or similar. The table below lists the options that were considered.

| Part | Initial Option | Free-tier Caveat |
|---|---|---|
| Front-end | Vercel | The Hobby plan does not deploy a **private** repository from a GitHub organization (reports in the Vercel community) |
| Back-end | Render | The service sleeps after 15 minutes of inactivity and takes about 1 minute to wake up |
| Database | Neon (managed PostgreSQL) | Check current free-tier limits |

### Database
- **Development:** PostgreSQL in a container, with Docker Compose, identical for the entire team.
- **Hosted environment:** PostgreSQL on Neon.
- **Schema:** the same Flyway migrations are applied to both.

Decided: the repository is public since 12/14, and the `main` branch is protected (pull request required, one approval from a `full-stack` code owner).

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
    APP_USER ||--o{ PLACE : registers
    APP_USER ||--o{ ASSESSMENT : writes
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
        varchar comment "optional"
        date visit_date
    }
```

### Constraints
- `email` is unique.
- The user table is `APP_USER` because `user` is a reserved word in PostgreSQL.
- The pair (`user_id`, `place_id`) is unique in `ASSESSMENT` (RN02).
- `entrance`, `restroom`, and `circulation` only accept `YES`, `PARTIAL`, `NO`, or `UNKNOWN` (RN01).
- All fields are required, except `comment`.

### Decisions
- **Language:** messages the person sees, including API error messages, must be in Portuguese. Only the code (names, comments, commits, pull requests) is in English. Decided on 12/19; the API still answers in English.
- **Default map view:** the map page asks the browser for the person's location and shows only the places within 5 km, nearest first, 5 at a time. The location is not stored and is not sent to our API. Outside services do get part of it: OpenStreetMap receives the requests for the map images of the area on the screen, and in the registration form Nominatim receives the point marked on the map, to find its address, and the approximate area of the map with an address search. The point of a registered place is sent to our API and is public. Without the location, the person searches for a city or neighborhood, and all places in the searched area count. From there the person can move the map anywhere, and the list follows the visible area. Decided on 12/22, replacing São Paulo (12/19).
- **Sign-in attempts:** the API must limit failed sign-in attempts to 5. Decided on 12/19; not built yet.
- **Criteria as columns:** there are three fixed criteria in the MVP, which keeps filtering simpler. If new criteria arise frequently, it will be worth separating them into their own table.
- **Category as text:** the column is text, and the API accepts only the closed list in [Place Categories](#place-categories).
- **Place summary calculated, not stored:** avoids stale data. See [Summary Rule](#summary-rule).

## Next Steps

1. Confirm template and required stack with Accelera Dev.
2. Decide how the first places enter the map (GERAL-10).
3. Decide what stays out of the MVP and what comes later (GERAL-08).
4. Write the end-to-end test script of the MVP (GERAL-11).
