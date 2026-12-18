# API

REST API of Acessibilidade no Bairro: Java 21, Spring Boot 4 and Maven.

## How to run

With JDK 21 and Docker running:

```bash
./mvnw spring-boot:run
```

Docker Compose starts PostgreSQL automatically and the API opens at http://localhost:8080.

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
| `GET` | `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html` | Not needed in `dev` only |
| any | `/error` (used internally by Spring) | Not needed |
| any | **everything else** | **Required** |

A new route is protected by default. To make it public, add it to `SecurityConfig` with its HTTP method, and add a test to `SecurityConfigTests`.

The table says what security allows. Of the `/api` routes above, sign up, sign in and the place list exist so far. Registering a place (`POST /api/places`) also exists and needs login.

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
| Blank field | `400` with `errors` |
| Unknown email or wrong password | `401` "Invalid email or password", the same for both |

- The email is stored in lower case, and is unique ignoring case.
- The password is stored only as a BCrypt hash. BCrypt reads at most 72 bytes, so longer passwords are refused. Accented letters take 2 bytes, emoji 4.
- Sign up does not sign in: the front-end calls `register`, then `login`.
- Sign up tells whether an email is already in use. Hiding it would need email confirmation, which is out of the MVP.

### List places

`GET /api/places`, without login and without parameters.

| Case | Status |
|---|---|
| Places registered | `200` with `id`, `name`, `category`, `latitude` and `longitude` of each one |
| No place yet | `200` with `[]` |

- The list is ordered by `id` and returns at most **500** places, the oldest ones. Places beyond that are not returned: filtering by visible area ([BE-16](https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro/issues/61)) is what solves it.
- It shows only place data, never who registered it.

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

```bash
curl -c cookies.txt http://localhost:8080/api/places
TOKEN=$(awk '/XSRF-TOKEN/{print $7}' cookies.txt)
curl -i -b cookies.txt -H "X-XSRF-TOKEN: $TOKEN" -X POST http://localhost:8080/api/places
# 401: the CSRF check passed, only the login is missing
```

### Places: `GET /api/places` (planned contract)

BE-07 builds the list without parameters (see "List places"); the parameters are not built yet. This is the single contract for BE-07, BE-16, BE-17 and BE-10, so each card does not invent its own. Public, no login. Every parameter is optional, and they combine with AND.

| Parameter | Meaning | Card |
|---|---|---|
| none | All places, up to the cap below | BE-07 |
| `north`, `south`, `east`, `west` | Visible area. All four or none | BE-16 |
| `q` | Part of the place name, ignoring case and accents | BE-17 |
| `category` | One value of the closed list in `PRODUCT.md` | BE-10 |
| criterion filters | Defined in BE-10, after the decision in GERAL-09 | BE-10 |

| Case | Status |
|---|---|
| List, even when empty (`[]`) | `200` with `id`, `name`, `category`, `latitude`, `longitude` per place |
| Only some of the four area values, a value out of range, `north` below `south` | `400` with `errors` |
| Unknown `category`, blank or too long `q` | `400` with `errors` |
| More places than the cap | At most 500 places (set in BE-07). BE-16 reviews this and documents any change here |

The list returns only place data. The rating summary comes from the place detail (BE-09).

### Before hosting

Swagger is public in every environment. Decide whether to turn it off in production.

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
