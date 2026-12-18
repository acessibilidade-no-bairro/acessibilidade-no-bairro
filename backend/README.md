# API

REST API of Acessibilidade no Bairro: Java 21, Spring Boot 4 and Maven.

## How to run

With JDK 21 and Docker running:

```bash
./mvnw spring-boot:run
```

Docker Compose starts PostgreSQL automatically and the API opens at http://localhost:8080.

If you already have a local database volume from an earlier configuration, recreate it with `docker compose down -v` before starting the application.

For now, Spring Security blocks all routes. The username is `user` and the password appears in the log.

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

Unexpected error (500):

```json
{
  "status": 500,
  "title": "Internal Server Error",
  "detail": "An unexpected error occurred."
}
```

Unexpected errors use a generic detail and do not expose internal exception information. Spring Security 401 and 403 responses do **not** yet follow this format.
