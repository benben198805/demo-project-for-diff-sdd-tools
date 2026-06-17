# External Integrations

**Analysis Date:** 2026-06-17

## APIs & External Services

**No third-party SaaS APIs at runtime.** The platform is self-contained: clients POST interaction telemetry to its own REST API. There is no live integration with OpenAI, Anthropic, or other LLM providers — only stored metrics from uploaded interaction records.

**Inbound REST API (this app):**
- Integration method: JSON over HTTP (`/api/**`)
- Auth: `X-API-Key` header validated by `ApiKeyAuthFilter`
- Primary consumers: React SPA (`frontend/src/services/`), external upload clients, k6 perf scripts

## Data Storage

**Databases:**
- PostgreSQL 16 — primary data store
  - Connection: `spring.datasource.url` in `application.yml` (local) or env vars in Docker
  - Client: Spring Data JPA + Hibernate
  - Migrations: Flyway in `src/main/resources/db/migration/` (`V1__init_schema.sql`, `V2__seed_model_pricing.sql`)
  - Schema: projects → experiments → iterations → interactions → tool_calls hierarchy

**File Storage:**
- None — prompts stored compressed in DB (`prompt_compressed BYTEA` via `GzipStringConverter`)

**Caching:**
- None — React Query caches API responses client-side only

## Authentication & Identity

**Auth Provider:**
- Custom API key (not OAuth/JWT user sessions)
  - Implementation: `ApiKeyAuthFilter` + `SecurityConfig`
  - Server config: `app.security.api-key` in `application.yml`
  - Client config: `VITE_API_KEY` env var → `X-API-Key` header in `apiClient.ts`
  - Session management: stateless (`SessionCreationPolicy.STATELESS`)

**Public endpoints:**
- Static SPA assets and SPA fallback (`SpaFallbackController`)
- `/actuator/health` (explicitly bypassed in filter)

## Monitoring & Observability

**Health/Metrics:**
- Spring Actuator — `/actuator/health`, `/actuator/info`, `/actuator/metrics`
  - Used by Docker health checks and `.github/workflows/perf.yml`

**Analytics:**
- None — product analytics are the platform's own purpose (LLM interaction metrics)

**Logs:**
- SLF4J/Logback (Spring Boot default) — stdout
  - Levels configured in `application.yml` (`com.llmanalytics: INFO`)

## CI/CD & Deployment

**Hosting:**
- Docker Compose — local/staging (`docker-compose.yml`: `db` + `app` services)
- Multi-stage Dockerfile — builds frontend + backend JAR, runs as non-root user

**CI Pipeline:**
- GitHub Actions — `.github/workflows/perf.yml`
  - Builds with Docker Compose, loads sample data, runs k6 load tests
  - Triggered on push/PR to `main`

**Spec-kit tooling (development only):**
- `.specify/` and `.github/agents/` — GitHub Copilot spec-kit agents/prompts
- Not runtime integrations; used for AI-assisted development workflow

## Environment Configuration

**Development:**
- Required: PostgreSQL reachable at configured JDBC URL
- Optional: `APP_API_KEY` / `app.security.api-key` (defaults to `dev-key-change-in-production`)
- Frontend dev: `VITE_API_KEY` must match backend key for API calls
- Secrets location: `.env.example` documents Docker vars (not committed with real secrets)

**Docker:**
- `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_HOST`, `POSTGRES_PORT`
- `APP_API_KEY` passed to app container
- Spring profile: `docker` (see `Dockerfile` ENTRYPOINT)

**Production:**
- Change default API key and DB credentials before deployment
- No secrets manager integration built in

## Webhooks & Callbacks

**Incoming:** None

**Outgoing:** None

---

*Integration audit: 2026-06-17*
*Update when adding/removing external services*
