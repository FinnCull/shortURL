# URL Shortener

[![CI](https://github.com/FinnCull/shortURL/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/FinnCull/shortURL/actions/workflows/ci.yml)

A small URL shortening service built with Spring Boot. Submit a long `https://` URL with an expiry date and get back a short link that redirects to it until it expires.

## Features

- Random 10-character short codes (`[A-Za-z0-9]`) generated with `SecureRandom`
- Optional per-link expiry dates; expired links return `410 Gone`
- URL validation on creation:
  - must be a well-formed `https://` URL with a host
  - links pointing back to this service are rejected
  - hosts resolving to private, loopback, link-local or other internal addresses are rejected
- Consistent JSON errors in [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) Problem Details format (`application/problem+json`)

## Tech stack

- Java 21
- Spring Boot 4 (Web MVC, Data JPA, Validation)
- PostgreSQL 18 (via Docker Compose) with Flyway migrations
- JUnit 5 / Mockito / MockMvc / Testcontainers for tests
- Frontend: React 19, TypeScript, Vite, Tailwind CSS, TanStack Query

## Getting started

### Prerequisites

- JDK 21 (`java -version` to check)
- Docker with Docker Compose (for the PostgreSQL database)

No Maven install needed; the project ships with the Maven wrapper.

### Run the app

Start PostgreSQL, then the app:

```bash
docker compose up -d
./mvnw spring-boot:run
```

The service starts on `http://localhost:8080`. Flyway applies any pending migrations on startup.

To stop the database, run `docker compose down`. Data persists in the `pgdata` volume; `docker compose down -v` wipes it.

### Run the frontend

Requires Node.js 20.19+ or 22.12+. With the backend running:

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. See [`frontend/README.md`](frontend/README.md) for details.

### Run the tests

```bash
./mvnw test                                   # all tests
./mvnw test -Dtest=LinkServiceTest            # one class
./mvnw test -Dtest=LinkServiceTest#resolveOriginalUrl_throwsWhenCodeMissing   # one method
```

Repository and application-context tests start a throwaway `postgres:18` container with Testcontainers, so Docker must be running. The container is separate from the one in `compose.yaml` and is removed when the tests finish.

> Note: `createLink_allowsPublicAddresses` performs real DNS lookups and requires network access.

## API

### Create a short link

`POST /api/links`

```bash
curl -i -X POST http://localhost:8080/api/links \
  -H "Content-Type: application/json" \
  -d '{"originalUrl": "https://example.com/some/long/path", "expiryDate": "2027-01-01T00:00:00"}'
```

| Field         | Type                          | Rules                         |
|---------------|-------------------------------|-------------------------------|
| `originalUrl` | string                        | required, valid `https://` URL |
| `expiryDate`  | ISO-8601 local date-time      | optional, must be in the future; omit or `null` for a link that never expires |

**Responses**

- `201 Created`: `Location` header points to the created link resource (`/api/links/{shortCode}`); the body describes the link, and `shortUrl` is the URL to share
  ```json
  {
    "shortCode": "aB3dE5fG7h",
    "shortUrl": "http://localhost:8080/aB3dE5fG7h",
    "originalUrl": "https://example.com/some/long/path",
    "expiryDate": "2027-01-01T00:00:00"
  }
  ```
- `400 Bad Request`: validation failure, or a body that isn't valid JSON / has an unparseable date
  ```json
  {
    "title": "Bad Request",
    "status": 400,
    "detail": "Request validation failed",
    "instance": "/api/links",
    "errors": [
      { "field": "originalUrl", "message": "must be a valid https:// URL" }
    ]
  }
  ```

### Get a link

`GET /api/links/{shortCode}`

```bash
curl -i http://localhost:8080/api/links/aB3dE5fG7h
```

| Status          | Meaning                                                        |
|-----------------|----------------------------------------------------------------|
| `200 OK`        | The link, in the same JSON shape as the create response. Expired links are still returned; check `expiryDate`. |
| `404 Not Found` | No link exists for that code                                   |

### Follow a short URL

`GET /{shortCode}`

```bash
curl -i http://localhost:8080/aB3dE5fG7h
```

| Status          | Meaning                                         |
|-----------------|-------------------------------------------------|
| `302 Found`     | Redirects to the original URL (`Location` header) |
| `404 Not Found` | No link exists for that code                    |
| `410 Gone`      | The link has expired                            |

### Errors

Every error response uses the Problem Details format with `Content-Type: application/problem+json`. Validation errors add an `errors` array (shown above). Unexpected server errors return `500` with a generic `detail`; the cause is logged, never returned to the client.

```json
{
  "title": "Not Found",
  "status": 404,
  "detail": "No link found for short code: aB3dE5fG7h",
  "instance": "/aB3dE5fG7h"
}
```

## Configuration

Set in `src/main/resources/application.properties`:

| Property                     | Default                                         | Description                                            |
|------------------------------|-------------------------------------------------|--------------------------------------------------------|
| `spring.datasource.url`      | `jdbc:postgresql://localhost:5432/urlshortener` | Database URL; override with the `DB_URL` env var       |
| `spring.datasource.username` | `urlshortener`                                  | Database user; override with `DB_USERNAME`             |
| `spring.datasource.password` | `urlshortener`                                  | Database password; override with `DB_PASSWORD`         |
| `app.base-url`               | `http://localhost:8080/`                        | Prefix used to build returned short URLs               |
| `app.domain`                 | `localhost`                                     | This service's domain; URLs pointing here are rejected |

The defaults match the database defined in `compose.yaml`.

## Database migrations

The schema is managed by Flyway. Migrations live in `src/main/resources/db/migration` and are named `V<version>__<description>.sql` (e.g. `V2__add_click_count.sql`). Hibernate runs with `ddl-auto=validate`, so it checks the entities against the schema but never changes it. Every schema change needs a new migration.

Never edit a migration that has already been applied; add a new one instead.

## Project structure

```
src/main/java/com/github/finncull/urlshortener/
├── controller/         # REST endpoints
├── service/            # Short code generation, URL validation, lookup
├── model/              # Link JPA entity
├── repository/         # Spring Data repository
├── dto/                # Request/response records (requests validated)
├── exception/          # Domain exceptions
└── exceptionhandler/   # Maps exceptions to HTTP responses

frontend/               # React + Vite web UI
```

## Roadmap

- [x] Persistent database (PostgreSQL + Flyway)
- [ ] Scheduled cleanup of expired links
- [ ] Custom aliases
- [ ] Click analytics
- [ ] Rate limiting on link creation
- [ ] OpenAPI docs
- [ ] CI via GitHub Actions
