# API

REST API of Acessibilidade no Bairro: Java 21, Spring Boot 4 and Maven.

## How to run

With JDK 21 and Docker running:

```bash
./mvnw spring-boot:run
```

Docker Compose starts PostgreSQL automatically and the API opens at http://localhost:8080. The database port only accepts connections from your own computer.

If you already have a local database volume from an earlier configuration, recreate it with `docker compose down -v` before starting the application.

API documentation (Swagger UI) is available only with the `dev` profile. Start with `dev` to open it:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Then open http://localhost:8080/swagger-ui.html. Without `dev` (for example, with the default command below), both `/swagger-ui.html` and `/v3/api-docs` return `404`:

```bash
./mvnw spring-boot:run
```

The documentation is public while enabled and lists the API routes, including routes still under testing. Do not activate the `dev` profile when deploying.

The project uses [Lombok](https://projectlombok.org/). If your IDE shows missing constructors, reload the Maven project and enable annotation processing.

## Security

The configuration is in `shared/security/SecurityConfig.java`.

### Who can call what

| Method | Path | Login |
|---|---|---|
| `GET` | `/api/places`, `/api/places/{id}` | Not needed |
| `POST` | `/api/auth/register`, `/api/auth/login` | Not needed |
| `POST` | `/api/auth/logout` | Not needed, but it needs the CSRF header |
| `GET` | `/api/auth/me` | Required |
| `GET` | `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html` | Not needed in `dev` only |
| any | `/error` (used internally by Spring) | Not needed |
| any | **everything else** | **Required** |

A new route is protected by default. To make it public, add it to `SecurityConfig` with its HTTP method, and add a test to `SecurityConfigTests`.

The table says what security allows. Of the `/api` routes above, sign up, sign in, the place list and the place detail exist so far. Registering a place (`POST /api/places`) and assessing it (`POST /api/places/{placeId}/assessments`) also exist and need login.

### Sign up and sign in

Both need the CSRF header (below).

`POST /api/auth/register` with `{ "name", "email", "password" }`:

| Case | Status |
|---|---|
| Account created | `201` with `{ "id", "name", "email" }` |
| Invalid field: bad email, password under 8 characters or over 72 bytes, blank name | `400` with `errors` |
| Email already in use, in any letter case | `409` "This email is already in use" |

`POST /api/auth/login` with `{ "email", "password" }`:

| Case | Status |
|---|---|
| Signed in | `200` with `{ "id", "name", "email" }` and the `JSESSIONID` session cookie |
| Blank field, or email over 254 characters | `400` with `errors` |
| Unknown email or wrong password | `401` "Invalid email or password", the same for both |
| 5 failed attempts for the same account or the same IP (details in "Limit of failed sign-ins") | `429` with the `Retry-After` header, in seconds |

- The email is stored in lower case, and is unique ignoring case.
- The password is stored only as a BCrypt hash. BCrypt reads at most 72 bytes, so longer passwords are refused. Accented letters take 2 bytes, emoji 4.
- Sign up does not sign in: the front-end calls `register`, then `login`.
- Sign up tells whether an email is already in use. Hiding it would need email confirmation, which is out of the MVP.

### Who is signed in and sign out

`GET /api/auth/me` (needs the session cookie):

| Case | Status |
|---|---|
| Signed in | `200` with `{ "id", "name", "email" }`, never the password or its hash |
| Not signed in | `401` "You need to log in", in the standard error format |
| The user of the session no longer exists | `401` "User no longer exists" |

`POST /api/auth/logout` (needs the CSRF header and the session cookie):

| Case | Status |
|---|---|
| Signed out | `204` without a body. The session is ended on the server, so the same `JSESSIONID` no longer works (`/api/auth/me` answers `401`) |
| Without the CSRF header | `403` |
| Not signed in | `204` (nothing to end) |

Logout only works with `POST`.

### Limit of failed sign-ins

`POST /api/auth/login` counts failed attempts (wrong password, unknown email, password over 72 bytes) per account and per IP, in memory.

- After **5 failures in a row**, the sixth attempt is refused with `429` and the `Retry-After` header (seconds, rounded up). The block lasts **1 hour** from the fifth failure.
- An attempt takes one of the 5 places **before** the password is checked, and gives it back if it does not fail. So parallel attempts cannot go over the limit. When failures and attempts in progress already fill the 5 places, the next one gets `429` with `Retry-After: 1`: this is not the 1 hour block, only a wait for the others to end.
- A server error (for example, the database is down) does not count as a failure.
- While blocked, even the correct password is refused. After the block ends, the count starts again from 1.
- A correct sign-in resets the count of the account, not the count of the IP.
- The account key is the email in lower case, converted once by `AuthService.normalizeEmail`. Sign up, the account search and the limit use the same text, so each account has one counter.
- An entry with no new failure for 24 hours is removed (a task runs every 10 minutes).

Limits to know:
- The counters live in the memory of the app: they are lost when the app restarts, and they work with one instance only.
- The IP is `request.getRemoteAddr()`. Behind a proxy (Vite in development, a reverse proxy in hosting) every user may look like the same IP, so the IP limit would block them together. Do not trust `X-Forwarded-For` without a proxy you control.
- Someone who knows an email can block that account for 1 hour by failing 5 times. This was accepted for the MVP.

### List places

`GET /api/places`, without login. The filters are optional and combine with AND:

| Parameter | Meaning |
|---|---|
| `category` | One value of the list in `PRODUCT.md` ("Place Categories") |
| `criterion` | `ENTRANCE`, `RESTROOM` or `CIRCULATION`: only places accessible in it. Repeat it to require more than one |

```text
GET /api/places?category=HEALTH&criterion=ENTRANCE&criterion=RESTROOM
```

| Case | Status |
|---|---|
| Places found | `200` with `id`, `name`, `category`, `latitude` and `longitude` of each one |
| No place yet, or none passes the filters | `200` with `[]` |
| Unknown `category` or `criterion` | `400` with `errors` |

How `criterion` decides if a place is accessible (the rule is in `PRODUCT.md`, "Summary Rule"):

| Who is asking | What counts | The place passes when |
|---|---|---|
| Not signed in, or did not assess the place | The average of all the answers, without `UNKNOWN` | It is above 50%. Exactly 50%, or no answers, does not pass |
| Signed in and assessed the place | Their own answer | They answered `YES`. `PARTIAL` and `NO` do not pass |
| Signed in and answered `UNKNOWN` | The average, as in the first row | It is above 50% |

So the same address can return different lists with and without login.

- The list is ordered by `id` and returns at most **500** places, the oldest ones. The filters run in the database, before this cut. Places beyond 500 are not returned: filtering by visible area ([BE-16](https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro/issues/61)) is what solves it.
- It shows only place data, never who registered it.

### Register a place

`POST /api/places` with `{ "name", "category", "latitude", "longitude" }`. Needs login and the CSRF header.

| Case | Status |
|---|---|
| Place registered | `201` with `{ "id", "name", "category", "latitude", "longitude" }` |
| Blank or long name (over 150), unknown category, coordinate out of range or with more than 20 decimal places | `400` |
| Not logged in | `401` |

### Assess a place

`POST /api/places/{placeId}/assessments` with `{ "entrance", "restroom", "circulation", "visitDate", "comment" }`. Needs login and the CSRF header.

- `entrance`, `restroom` and `circulation`: `YES`, `PARTIAL`, `NO` or `UNKNOWN`.
- `visitDate`: `YYYY-MM-DD`, from `2000-01-01` to tomorrow.
- `comment`: optional, up to 500 characters.

| Case | Status |
|---|---|
| Assessment saved | `201` with `id`, `comment`, the three answers and `visitDate` |
| Invalid field | `400` |
| Not logged in | `401` |
| Place does not exist | `404` "Place not found" |
| This user already assessed this place | `409` "You have already assessed this place" |

The author is always the signed in user and is never returned.

### Place detail

`GET /api/places/{id}`, without login and without parameters.

| Case | Status |
|---|---|
| Place exists | `200` with the place, its summary and its latest assessments (below) |
| Place does not exist | `404` "Place not found" |

```json
{
  "id": 1,
  "name": "Padaria Central",
  "category": "OTHER",
  "latitude": 43.41,
  "longitude": -3.44,
  "summary": {
    "entrance": { "answers": 5, "percentage": 70.0 },
    "restroom": { "answers": 0, "percentage": null },
    "circulation": { "answers": 5, "percentage": 0.0 }
  },
  "assessments": [
    {
      "id": 12,
      "entrance": "YES",
      "restroom": "PARTIAL",
      "circulation": "UNKNOWN",
      "comment": "Rampa na porta",
      "visitDate": "2026-12-17",
      "mine": false
    }
  ]
}
```

- **Summary:** calculated, not stored, per criterion, from **all** the assessments of the place, even when the list below is cut (55 assessments give `"answers": 55`). `UNKNOWN` is left out of the count. The rule is in `PRODUCT.md` ("Summary Rule").
- **`percentage`:** `(YES + 0.5 × PARTIAL) ÷ (YES + PARTIAL + NO) × 100`. It is `null` when nobody answered `YES`, `PARTIAL` or `NO`, and then `answers` is `0`. The front end writes the message for that case. `0.0` is different from `null`: everybody answered `NO`.
- **`assessments`:** at most **50**, from the most recent visit to the oldest (same date: the newest assessment first). Assessments beyond the 50th are not returned.
- **`mine`:** `true` only for the assessment of the signed in user. Without login, or when the user did not assess the place, every item has `false`. The cap can leave the user's own assessment out of the list.
- The cap of 50 is a team decision (12/19), so the screen does not show too much information. The summary is not affected.
- It never returns who assessed the place, nor who registered it.

### Why session and cookie, not token

We use a **server session**, identified by a cookie.

- There is one back-end and one web front-end, so there is nobody else to hand a token to.
- Spring Security already provides it: no extra library and no token signing keys.
- Logout is simple, because the server just discards the session. A JWT stays valid until it expires.
- The session cookie is `HttpOnly`, so JavaScript cannot read it. A token kept in `localStorage` can be stolen by a malicious script.

The price:

- We need CSRF protection (below).
- The front-end and the API must look like **the same site** to the browser. In development, use a Vite proxy for `/api` ([FE-02](https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro/issues/15)). There is no CORS configuration. This also has to be solved by the [hosting decision](https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro/issues/8): with front-end and API on different domains, the browser may block the cookie.

### CSRF: what the front-end must do

The browser sends the session cookie by itself, even when another site triggers the request. So every `POST`, `PUT`, `PATCH` and `DELETE` must also prove it comes from our front-end, **including sign up and sign in**:

1. Make any `GET` request. The response sets the `XSRF-TOKEN` cookie.
2. Read that cookie in JavaScript.
3. Send its value in the `X-XSRF-TOKEN` header.

Without the header, the answer is 403, even before the login is checked.

Signing in replaces the token: the response of `login` sets a new `XSRF-TOKEN` cookie. Read the cookie again before each request instead of keeping its value.

```bash
curl -c cookies.txt http://localhost:8080/api/places
TOKEN=$(awk '/XSRF-TOKEN/{print $7}' cookies.txt)
curl -i -b cookies.txt -H "X-XSRF-TOKEN: $TOKEN" -X POST http://localhost:8080/api/places
# 401: the CSRF check passed, only the login is missing
```

### Places: `GET /api/places` (contract)

The list and the `category` and `criterion` filters are built (see "List places"); the visible area and `q` are not built yet. This is the single contract for BE-07, BE-16, BE-17 and BE-10, so each card does not invent its own. Public, no login. Every parameter is optional, and they combine with AND.

| Parameter | Meaning | Card |
|---|---|---|
| none | All places, up to the cap below | BE-07 |
| `north`, `south`, `east`, `west` | Visible area. All four or none | BE-16 |
| `q` | Part of the place name, ignoring case and accents | BE-17 |
| `category` | One value of the closed list in `PRODUCT.md` | BE-10 |
| `criterion` | `ENTRANCE`, `RESTROOM` or `CIRCULATION`. It can be repeated | BE-10 |

| Case | Status |
|---|---|
| List, even when empty (`[]`) | `200` with `id`, `name`, `category`, `latitude`, `longitude` per place |
| Only some of the four area values, a value out of range, `north` below `south` | `400` with `errors` |
| Unknown `category` or `criterion`, blank or too long `q` | `400` with `errors` |
| More places than the cap | At most 500 places (set in BE-07). BE-16 reviews this and documents any change here |

The list returns only place data. The rating summary comes from the place detail (see "Place detail").

### Before hosting

- Swagger is already limited to the `dev` profile (see the top of this file).
- The limit of failed sign-ins exists (see "Limit of failed sign-ins"). Before hosting, review the IP and the memory limits described there.

## Checks

```bash
./mvnw verify
```

## Error format

Errors handled by the API use `ProblemDetail` ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)), with the `application/problem+json` content type.

| Field | Content |
|---|---|
| `status` | HTTP status code |
| `title` | Status name |
| `detail` | Error description |
| `errors` | Only on validation errors: list with `field` and `message` |

Messages are always in English today, whatever the browser language. The team decided on 12/19 that the messages the person sees must be in Portuguese, with only the code in English; this is not built yet. Text with the null character (`\u0000`) is refused with 400, because PostgreSQL cannot store it. A body that cannot be read, such as an unknown enum value, gets 400 without `errors`.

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

Not logged in (401):

```json
{
  "status": 401,
  "title": "Unauthorized",
  "detail": "You need to log in"
}
```

No permission, or missing CSRF token (403):

```json
{
  "status": 403,
  "title": "Forbidden",
  "detail": "You don't have permission"
}
```

Security errors are written by the classes in `shared/security`, because they happen in a filter, before `GlobalExceptionHandler`.

Unexpected error (500):

```json
{
  "status": 500,
  "title": "Internal Server Error",
  "detail": "An unexpected error occurred."
}
```

Unexpected errors use a generic detail and do not expose internal exception information.
