# Technology Stack

**Analysis Date:** 2026-06-17

## Languages

**Primary:**
- Java 21 — Spring Boot backend (`src/main/java/com/llmanalytics/`)
- TypeScript 5.6 — React frontend (`frontend/src/`)

**Secondary:**
- SQL — Flyway migrations in `src/main/resources/db/migration/`
- YAML — Spring configuration (`application.yml`, `application-docker.yml`)

## Runtime

**Environment:**
- JVM 21 (Eclipse Temurin in Docker; Microsoft JDK 21 referenced in Surefire config)
- Node.js 20.x — frontend dev/build (pinned in `pom.xml` as v20.17.0)

**Package Manager:**
- Maven — backend build and dependency management (`pom.xml`)
- npm 10.x — frontend dependencies (`frontend/package-lock.json`)

## Frameworks

**Core (Backend):**
- Spring Boot 3.3.5 — web API, JPA, security, validation, actuator
- Spring Data JPA — repository layer
- Spring Security — API key authentication for `/api/**`
- Flyway 10.17.3 — schema migrations
- MapStruct 1.6.2 — DTO mapping (Spring component model)
- Lombok 1.18.36 — boilerplate reduction

**Core (Frontend):**
- React 18.3 — UI
- React Router 6.26 — client routing
- Ant Design 5.21 — component library
- TanStack React Query 5.59 — server state / caching
- Recharts 2.13 — dashboard charts
- Axios 1.7 — HTTP client
- Vite 5.4 — dev server and production bundling

**Testing:**
- JUnit 5 + Spring Boot Test — backend unit/controller tests
- Testcontainers 1.20.1 — PostgreSQL integration tests
- Vitest 2.1 — frontend unit tests
- Testing Library React 16 — component tests
- k6 — load/performance tests (`.github/workflows/perf.yml`)

**Build/Dev:**
- frontend-maven-plugin — embeds Node/npm and builds React during `mvn package`
- maven-resources-plugin — copies `frontend/dist` into Spring static resources
- SpotBugs + Checkstyle — static analysis on `mvn verify` (non-blocking)
- Docker multi-stage build — `Dockerfile` + `docker-compose.yml`

## Key Dependencies

**Critical:**
- PostgreSQL driver + Flyway — primary persistence
- hypersistence-utils-hibernate-63 — JSONB and custom type support
- Spring Security + custom `ApiKeyAuthFilter` — API authentication

**Infrastructure:**
- HikariCP (via Spring Boot) — connection pooling
- Spring Actuator — health/metrics endpoints

**Frontend:**
- `@tanstack/react-query` — data fetching hooks in `frontend/src/hooks/`
- `antd` + `@ant-design/icons` — layout, tables, forms, spinners

## Configuration

**Environment:**
- Backend: `src/main/resources/application.yml` (local defaults), `application-docker.yml` (container profile)
- Docker: `.env.example` → `docker-compose.yml` env vars (`POSTGRES_*`, `APP_API_KEY`)
- Frontend: `VITE_API_KEY` via Vite env (`frontend/src/services/apiClient.ts`)

**Build:**
- `pom.xml` — Java deps, Maven plugins, frontend build integration
- `frontend/vite.config.ts` — Vite/React plugin config
- `frontend/tsconfig.json` — TypeScript compiler options
- `checkstyle.xml` — Java style rules

## Platform Requirements

**Development:**
- Java 21 JDK
- Maven 3.x
- Node 20+ (or rely on frontend-maven-plugin to install Node during Maven build)
- Docker optional but recommended for PostgreSQL (`docker compose up db`)

**Production:**
- Docker Compose or container runtime (multi-stage `Dockerfile`)
- PostgreSQL 16
- Single JAR serves API + static React SPA on port 8080

---

*Stack analysis: 2026-06-17*
*Update after major dependency changes*
