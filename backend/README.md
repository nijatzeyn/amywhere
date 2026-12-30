# Amywhere API

Java 21, Spring Boot, PostgreSQL. You need JDK 21 and Docker.

```bash
cd backend
docker compose up -d      # local PostgreSQL
./mvnw spring-boot:run    # http://localhost:8080
./mvnw verify             # all tests; they start their own throwaway PostgreSQL
```

- API page: http://localhost:8080/swagger-ui.html
- OpenAPI file: http://localhost:8080/v3/api-docs
- Example: http://localhost:8080/v1/destinations?locale=az

## How the code is organised

Packages follow features, not layers. `destination` is the example to copy:

| File | Role |
| --- | --- |
| `DestinationController` | HTTP only: URL and parameters |
| `DestinationService` | Business logic and transactions |
| `DestinationTranslationRepository` | Database queries |
| `Destination`, `DestinationTranslation` | Tables as Java classes (entities) |
| `DestinationResponse` | JSON sent to the client; entities never leave the service |

Shared code is in `common`. Every error has the `ApiError` shape with a code from `ErrorCode`.

The database schema changes only through a new file in `src/main/resources/db/migration`
(`V3__...sql`). Never edit a migration that has already been merged.

Secrets are never committed. Database settings come from `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`.
