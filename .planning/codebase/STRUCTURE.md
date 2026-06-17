# Codebase Structure

**Analysis Date:** 2026-06-17

## Directory Layout

```
spec-kit-spring-react-demo/
├── src/
│   ├── main/
│   │   ├── java/com/llmanalytics/   # Spring Boot backend
│   │   └── resources/
│   │       ├── application*.yml       # Spring config
│   │       └── db/migration/          # Flyway SQL migrations
│   └── test/java/com/llmanalytics/  # JUnit tests
├── frontend/
│   ├── src/                           # React SPA source
│   ├── dist/                          # Vite build output (copied to Spring static)
│   └── package.json
├── .specify/                          # spec-kit templates & constitution
├── .github/
│   ├── agents/                        # Copilot agent definitions
│   ├── prompts/                       # spec-kit prompt templates
│   └── workflows/                     # CI (perf tests)
├── pom.xml                            # Maven root build
├── Dockerfile                         # Multi-stage container build
├── docker-compose.yml                 # Postgres + app
└── README.md                          # spec-kit demo walkthrough
```

## Directory Purposes

**`src/main/java/com/llmanalytics/api/`:**
- Purpose: HTTP layer
- Contains: controllers, DTOs, `GlobalExceptionHandler`, response envelopes
- Key files: `controller/InteractionController.java`, `dto/CreateInteractionRequest.java`
- Subdirectories: `controller/`, `dto/`

**`src/main/java/com/llmanalytics/domain/`:**
- Purpose: Core business logic and persistence
- Contains: JPA entities, repositories, services
- Key files: `service/InteractionService.java`, `model/Interaction.java`
- Subdirectories: `model/`, `repository/`, `service/`, `service/exception/`

**`src/main/java/com/llmanalytics/config/`:**
- Purpose: Spring configuration
- Contains: Security, SPA fallback, auth filter
- Key files: `SecurityConfig.java`, `ApiKeyAuthFilter.java`, `SpaFallbackController.java`

**`src/main/java/com/llmanalytics/infra/`:**
- Purpose: Infrastructure helpers
- Contains: Sample data seeding, JPA converters
- Key files: `seed/SampleDataLoader.java`, `persistence/GzipStringConverter.java`

**`frontend/src/pages/`:**
- Purpose: Route-level UI screens
- Contains: Dashboard, Comparison, Interactions
- Key files: `Dashboard/Dashboard.tsx`, `Comparison/Comparison.tsx`, `Interactions/InteractionsList.tsx`

**`frontend/src/components/`:**
- Purpose: Reusable UI and charts
- Contains: Layout, metric cards, Recharts wrappers
- Key files: `Layout.tsx`, `charts/TimelineChart.tsx`, `ProjectSelector.tsx`

**`frontend/src/services/` + `frontend/src/hooks/`:**
- Purpose: API access and React Query integration
- Key files: `apiClient.ts`, `dashboardService.ts`, `useDashboard.ts`

**`.specify/`:**
- Purpose: spec-kit project memory and templates from `specify init`
- Key files: `memory/constitution.md`, `templates/*.md`

## Key File Locations

**Entry Points:**
- `src/main/java/com/llmanalytics/LlmAnalyticsApplication.java` — Spring Boot main
- `frontend/src/main.tsx` — React DOM mount
- `frontend/src/App.tsx` — routes and providers

**Configuration:**
- `pom.xml` — backend deps and build pipeline
- `src/main/resources/application.yml` — datasource, Flyway, API key default
- `frontend/vite.config.ts` — Vite dev proxy/build
- `docker-compose.yml` — local stack
- `.env.example` — Docker env template

**Core Logic:**
- `domain/service/InteractionService.java` — ingest pipeline
- `domain/service/DashboardService.java` — dashboard aggregations
- `domain/service/ComparisonService.java` — iteration comparison metrics

**Testing:**
- `src/test/java/com/llmanalytics/service/` — unit tests
- `src/test/java/com/llmanalytics/api/` — MockMvc controller tests
- `src/test/java/com/llmanalytics/integration/` — Testcontainers integration tests
- `frontend/src/pages/**/*.test.tsx` — Vitest component tests

**Documentation:**
- `README.md` — spec-kit demo instructions
- `.specify/memory/constitution.md` — project principles for AI agents

## Naming Conventions

**Java files:**
- PascalCase classes: `InteractionController.java`, `InteractionService.java`
- Package by layer: `api`, `domain.model`, `domain.service`, `config`, `infra`
- Tests: `*Test.java` suffix; integration tests under `integration/` package

**Frontend files:**
- PascalCase for React components: `Dashboard.tsx`, `MetricCard.tsx`
- camelCase for services/hooks: `apiClient.ts`, `useInteractions.ts`
- Colocated tests: `Dashboard.test.tsx` next to component
- Page folders match route names: `pages/Dashboard/`, `pages/Comparison/`

**Database:**
- Flyway: `V{n}__description.sql` in `db/migration/`
- Tables: snake_case plural (`interactions`, `tool_calls`)

## Where to Add New Code

**New REST endpoint:**
- Controller: `src/main/java/com/llmanalytics/api/controller/`
- DTOs: `src/main/java/com/llmanalytics/api/dto/`
- Service logic: `src/main/java/com/llmanalytics/domain/service/`
- Tests: `src/test/java/com/llmanalytics/api/` + service unit tests

**New DB table/column:**
- Flyway migration: `src/main/resources/db/migration/V{n}__*.sql`
- Entity: `domain/model/`
- Repository: `domain/repository/`

**New UI page:**
- Page: `frontend/src/pages/{Name}/`
- Route: register in `frontend/src/App.tsx`
- API: add service in `frontend/src/services/` + hook in `frontend/src/hooks/`

**New chart/metric:**
- Aggregation: extend `DashboardService` or add service method
- Chart component: `frontend/src/components/charts/`
- Wire through dashboard hook and page

## Special Directories

**`frontend/dist/`:**
- Purpose: Production frontend build
- Source: `npm run build` / Vite
- Committed: No (generated; copied into `target/classes/static` during Maven build)

**`target/`:**
- Purpose: Maven build output, test reports
- Committed: No (gitignored)

**`.specify/` and `.github/agents/`:**
- Purpose: AI development workflow artifacts (spec-kit)
- Committed: Yes — part of demo repo, not runtime code

---

*Structure analysis: 2026-06-17*
*Update when directory structure changes*
