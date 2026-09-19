# orpheum-api — agent instructions

## Stack

- **Ktor 3.2.2** (Netty engine), **Kotlin 2.2.20**, JVM 21
- **Exposed ORM (v1 legacy)** — imports use `org.jetbrains.exposed.v1.*`, **not** `org.jetbrains.exposed.sql.*`
- PostgreSQL + Flyway (runs on startup in `DatabaseImpl.init`), HikariCP
- Koin DI (`io.insert-koin:koin-ktor`), kotlinx.serialization, JWT (Auth0 `java-jwt`)
- **SeaweedFS** file storage — proxied via Ktor `HttpClient(CIO)` with `expectSuccess = false`

## Commands

```sh
./gradlew build          # compile + test
./gradlew test           # run all tests (ServerTest.kt)
./gradlew shadowJar      # fat JAR -> build/libs/shadow.jar
./gradlew run            # start dev server (port 8079)
```

No CI workflows present.

## Response models

- **Album** includes `artist_name` (sourced via `AlbumEntity.artist.name`)
- **Track** includes `artist_name` (sourced via `TrackEntity.album.artist.name`)

## Key quirks

- **Port**: `application.yaml` sets `ktor.deployment.port: 8079` (not 8080)
- **Env file**: `.env` parsed manually by `Utils.EnvLoader` (no dotenv library), falls back to `System.getenv()`
- **DB**: Flyway migration at `src/main/resources/db/migrations/`. Uses `gen_random_uuid()`. DB config loaded from env (`NEOSERVER_PG_*`)
- **Auth**: JWT HMAC256 with custom cookie fallback (`auth_token` cookie parsed in `Authentication.kt:19`)
- **Admin track upload**: multipart form → SeaweedFS `PUT` at `format("$WEED_URL/orpheum/%s-%s", UUID, safeFilename)`
- **AppCDS**: JVM args in `build.gradle.kts:20` — `-XX:SharedArchiveFile=neotica-shared.jsa -Xshare:auto`
- **HTTP client**: `expectSuccess = false` — intentional, used for SeaweedFS proxy (expects non-2xx)
- **kotlinx.serialization**: JSON fields use `@SerialName` (snake_case), not camelCase

## Architecture

- Entrypoint: `src/main/kotlin/Application.kt:10` → `io.ktor.server.netty.EngineMain.main(args)`
- Routes in `Routing.kt` — injects 4 route classes via Koin: `CatalogRoute`, `AdminRoute`, `PlaylistRoute`, `StreamRoute`
- Full endpoint reference: [`ENDPOINTS.md`](./ENDPOINTS.md)
- Package `id.neotica`, layered as `route/` → `domain/` (interfaces + models) → `data/` (Exposed DAO + repository impls)
- Single module, not a monorepo

## Database conventions

- All primary keys: `UUID` with `DEFAULT gen_random_uuid()`
- Exposed entity pattern: `UUIDTable` + `UUIDEntity` + `UUIDEntityClass` companion
- `dbQuery {}` suspend wrapper in `NeoDatabase` runs `transaction {}` on `Dispatchers.IO`
- Models: DAO entities in `data/dao/`, domain models in `domain/model/`, mappers in `domain/repository/mapper/`

## Testing

Single test file `ServerTest.kt` — uses `testApplication { }` (Ktor test host). No test deps beyond `kotlin.test`.
