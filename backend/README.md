# API

REST API of Acessibilidade no Bairro: Java 21, Spring Boot 4 and Maven.

## How to run

With JDK 21 and Docker running:

```bash
./mvnw spring-boot:run
```

Docker Compose starts PostgreSQL automatically and the API opens at http://localhost:8080.

If you already have a local database volume from an earlier configuration, recreate it with `docker compose down -v` before starting the application.

API documentation (Swagger UI): http://localhost:8080/swagger-ui.html

The project uses [Lombok](https://projectlombok.org/). If your IDE shows missing constructors, reload the Maven project and enable annotation processing.

## Security

The configuration is in `shared/security/SecurityConfig.java`.

### Who can call what

| Method | Path | Login |
|---|---|---|
| `GET` | `/api/places`, `/api/places/{id}` | Not needed |
| `POST` | `/api/auth/register`, `/api/auth/login` | Not needed |
| `GET` | `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html` | Not needed |
| any | `/error` (used internally by Spring) | Not needed |
| any | **everything else** | **Required** |

A new route is protected by default. To make it public, add it to `SecurityConfig` with its HTTP method, and add a test to `SecurityConfigTests`.

The table says what security allows. The `/api` routes above do not exist yet.

> [!NOTE]
> There is no way to log in yet: sign up and sign in come with [BE-05](https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro/issues/16). Until then, protected routes always answer 401. Spring still prints a generated password in the log, but nothing uses it.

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

Unexpected errors (500) do **not** follow this format yet.
