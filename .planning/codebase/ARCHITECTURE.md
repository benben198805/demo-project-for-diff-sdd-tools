# Architecture

**Analysis Date:** 2026-06-17

## Pattern Overview

**Overall:** Monolithic full-stack web application — Spring Boot REST API with embedded React SPA, layered backend, PostgreSQL persistence.

**Key Characteristics:**
- Single deployable JAR serves API and static frontend
- Domain hierarchy: Project → Experiment → Iteration → Interaction (+ ToolCalls)
- Stateless API authentication via API key
- Ingest-on-write: clients POST full interaction payloads; server upserts hierarchy entities
- Read-optimized dashboard/comparison queries via dedicated query services

## Layers

**Presentation (API):**
- Purpose: HTTP endpoints, request validation, response envelopes
- Contains: `@RestController` classes in `com.llmanalytics.api.controller`
- Depends on: domain services, DTOs
- Used by: React frontend, external ingest clients

**Application / Domain Services:**
- Purpose: Business logic, transactions, ingest orchestration, aggregations
- Contains: `com.llmanalytics.domain.service.*` (e.g. `InteractionService`, `DashboardService`, `ComparisonService`)
- Depends on: repositories, other services
- Used by: controllers

**Persistence:**
- Purpose: JPA entities and Spring Data repositories
- Contains: `com.llmanalytics.domain.model`, `com.llmanalytics.domain.repository`
- Depends on: PostgreSQL via Hibernate
- Used by: domain services

**Infrastructure:**
- Purpose: Cross-cutting technical concerns (security, seed data, type converters)
- Contains: `com.llmanalytics.config`, `com.llmanalytics.infra`
- Depends on: Spring framework
- Used by: entire backend

**Frontend (SPA):**
- Purpose: Dashboard, comparison, interaction browsing UI
- Contains: pages, hooks, services, chart components under `frontend/src/`
- Depends on: REST API via Axios + React Query
- Used by: browser clients

## Data Flow

**Interaction Ingest (`POST /api/interactions`):**

1. Client sends `CreateInteractionRequest` with project/experiment/iteration names and metrics
2. `InteractionController` validates input (`@Valid`)
3. `InteractionService.ingest()` resolves or creates Project → Experiment → Iteration
4. Computes latency, tokens/sec, estimated cost from `ModelPricingRepository`
5. Persists `Interaction` + nested `ToolCall` rows in one transaction
6. Returns `InteractionDetailResponse` wrapped in `SuccessEnvelope`

**Dashboard Read (`GET /api/dashboard/summary`):**

1. `DashboardController` receives optional project filter
2. `DashboardService` aggregates interactions (tokens by model, latency buckets, timeline, tool usage)
3. Returns chart-ready DTOs to frontend hooks (`useDashboard`)

**SPA Navigation:**

1. Browser loads static assets from Spring (`/static` or SPA fallback)
2. React Router renders Dashboard / Comparison / Interactions
3. `ProjectContext` holds selected project; hooks fetch filtered API data
4. Recharts components render aggregated metrics

**State Management:**
- Server: stateless; all state in PostgreSQL
- Client: React Query cache + `ProjectContext` for selected project

## Key Abstractions

**SuccessEnvelope / ErrorEnvelope:**
- Purpose: Consistent JSON API response shape
- Examples: `SuccessEnvelope.of(data)`, `ErrorEnvelope.withFieldErrors(...)`
- Pattern: Wrapper types in `com.llmanalytics.api`

**Domain hierarchy services:**
- Purpose: Find-or-create named entities with normalized names
- Examples: `ProjectService`, `ExperimentService`, `IterationService`
- Pattern: `@Transactional` services with duplicate-name exceptions

**Query vs command split:**
- Purpose: Separate write path from read/query complexity
- Examples: `InteractionService` (ingest/delete) vs `InteractionQueryService` (list/filter/detail)
- Pattern: Dedicated query service with filter DTOs

**Frontend service + hook pattern:**
- Purpose: Isolate HTTP from UI components
- Examples: `dashboardService.ts` + `useDashboard.ts`
- Pattern: Axios client → React Query hook → page component

## Entry Points

**Backend:**
- Location: `com.llmanalytics.LlmAnalyticsApplication`
- Triggers: `java -jar app.jar` or Spring Boot run
- Responsibilities: Bootstraps Spring context, Flyway migrations, serves API + static files

**REST controllers:**
- Location: `com.llmanalytics.api.controller.*`
- Routes: `/api/projects`, `/api/interactions`, `/api/dashboard`, `/api/comparison`, `/api/admin`
- Triggers: HTTP requests with valid API key

**Frontend:**
- Location: `frontend/src/main.tsx` → `App.tsx`
- Triggers: Browser load
- Responsibilities: Router setup, lazy-loaded pages, global layout

## Error Handling

**Strategy:** Centralized `@RestControllerAdvice` with typed domain exceptions

**Patterns:**
- Validation errors → 422 with field errors (`GlobalExceptionHandler.handleValidation`)
- `EntityNotFoundException` → 404
- `DuplicateNameException` → 409
- Unhandled → 500 with generic message (logged server-side)
- Frontend: Axios interceptor attaches `ErrorEnvelope` to rejected promises

## Cross-Cutting Concerns

**Logging:**
- SLF4J via Lombok `@Slf4j` on handlers/services
- Errors logged in generic exception handler

**Validation:**
- Jakarta Bean Validation on request DTOs (`@Valid`, `@NotNull`, etc.)
- Controller-level `@DateTimeFormat` for query params

**Authentication:**
- `ApiKeyAuthFilter` — SHA-256 hash comparison, constant-time `MessageDigest.isEqual`
- Spring Security permits non-API routes; `/api/**` requires authentication

**SPA routing:**
- `SpaFallbackController` forwards non-API routes to `index.html` for client-side routing

---

*Architecture analysis: 2026-06-17*
*Update when major patterns change*
