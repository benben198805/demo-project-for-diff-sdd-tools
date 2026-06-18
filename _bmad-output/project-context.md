---
project_name: spec-kit-spring-react-demo
user_name: Qlyan
date: '2026-06-18'
sections_completed:
  - technology_stack
  - language_rules
  - framework_rules
  - testing_rules
  - quality_rules
  - workflow_rules
  - anti_patterns
status: complete
rule_count: 42
optimized_for_llm: true
---

# Project Context for AI Agents

_This file contains critical rules and patterns that AI agents must follow when implementing code in this project. Focus on unobvious details that agents might otherwise miss._

---

## Technology Stack & Versions

| Layer | Technology | Version |
|-------|------------|---------|
| Backend | Spring Boot | 3.3.5 |
| Language (backend) | Java | 21 |
| ORM | Spring Data JPA / Hibernate | (Boot managed) |
| Database | PostgreSQL | 16 |
| Migrations | Flyway | 10.17 |
| Mapping | MapStruct | 1.6.2 |
| Boilerplate | Lombok | 1.18.36 |
| Frontend | React | 18.3 |
| Build (frontend) | Vite | 5.4 |
| Language (frontend) | TypeScript | 5.6 |
| UI | Ant Design | 5.21 |
| Charts | Recharts | 2.13 |
| Server state | TanStack React Query | 5.59 |
| HTTP | Axios | 1.7 |
| Node (build) | Node.js | 20.17 |

**Deployment:** Single JAR — React built into `target/classes/static/` via `frontend-maven-plugin`. Docker multi-stage build in `Dockerfile`.

**Brownfield docs:** See `docs/index.md` for architecture, API contracts, and data models.

---

## Critical Implementation Rules

### Language-Specific Rules

**Java:**
- Use **Java 21** features; do not downgrade language level.
- DTOs are **Java records** in `api/dto/` — immutable, constructor-based.
- Domain exceptions: `EntityNotFoundException` → 404, `DuplicateNameException` → 409. Throw these from services; never return null for missing entities.
- Use `@Transactional` on service classes/methods that write data.
- `open-in-view: false` — do not rely on lazy loading outside service layer.
- Prompts stored via `GzipStringConverter` as compressed BYTEA — never persist raw prompt text in plain columns.
- Hierarchy names use **normalised_name** (lowercase) for uniqueness; display `name` separately.
- Use `OffsetDateTime` for all timestamps — not `LocalDateTime`.

**TypeScript:**
- Strict typing in `frontend/src/types/api.ts` — mirror backend DTO shapes.
- Use `unwrap()` from `apiClient.ts` to extract data from `SuccessEnvelope<T>`.
- Env vars via `import.meta.env.VITE_*` — API key is `VITE_API_KEY`.

### Framework-Specific Rules

**Spring Boot (backend):**
- All `/api/**` endpoints return **`SuccessEnvelope<T>`** — `{ "data": T, "timestamp": "..." }`.
- Errors handled by `GlobalExceptionHandler` → **`ErrorEnvelope`** with `code`, `message`, optional `fieldErrors`.
- Auth: **`X-API-Key`** header required on `/api/**`. Config key: `app.security.api-key`. Static assets and SPA routes are public.
- New REST controllers go in `api/controller/` with `@RequestMapping("/api/...")`.
- Business logic in `domain/service/` — controllers stay thin (validate, delegate, wrap).
- JPA entities in `domain/model/`, repos in `domain/repository/`.
- **Schema changes:** add Flyway migration in `src/main/resources/db/migration/V{N}__*.sql`. Never change `ddl-auto` from `validate`.
- MapStruct processors configured with `defaultComponentModel=spring` — use `@Mapper(componentModel = "spring")` if adding mappers.
- Ingest flow auto-creates Project → Experiment → Iteration via `findOrCreate` — preserve this pattern for hierarchy mutations.

**React (frontend):**
- Pages lazy-loaded in `App.tsx` via `React.lazy()` + `Suspense`.
- Server state: **TanStack Query** hooks in `hooks/` — do not fetch directly in components.
- API calls: thin wrappers in `services/` using shared `apiClient`.
- Global project filter: **`ProjectContext`** — pass `projectId` to dashboard/comparison queries.
- UI components: **Ant Design only** — no ad-hoc CSS unless Ant Design cannot express it (constitution requirement).
- Charts: Recharts components in `components/charts/`.
- Routes: `/`, `/comparison`, `/interactions` — add nav link in `Layout.tsx` when adding pages.
- Dev proxy: Vite proxies `/api` → `localhost:8080` — frontend always uses relative `/api` base URL.

### Testing Rules

**Backend:**
- Unit tests: `src/test/java/.../service/*Test.java` — mock repos, test happy path + edge cases.
- Controller tests: `@WebMvcTest` — **must `@Import` `GlobalExceptionHandler`, `SecurityConfig`, `ApiKeyAuthFilter`** and send `X-API-Key` header in requests.
- Integration tests: `src/test/java/.../integration/` — use Testcontainers PostgreSQL; run via **`mvn verify`** (Failsafe), not Surefire.
- Surefire **excludes** `**/integration/**` — place integration tests there.
- Test naming: `*Test.java` for unit/controller; integration tests in `integration/` package.

**Frontend:**
- Vitest + Testing Library in `*.test.tsx` co-located with components/pages.
- Mock `ProjectContext` and services with `vi.mock()` — wrap with `QueryClientProvider` (`retry: false`).
- Run: `cd frontend && npm test`.

### Code Quality & Style Rules

- **Checkstyle** (`checkstyle.xml`) and **SpotBugs** run on `mvn verify` — `failsOnError: false` but fix violations when touched.
- Frontend: ESLint + Prettier — `npm run lint`, `npm run format`.
- Package layout: `com.llmanalytics.{api,domain,config,infra}` — do not create parallel package structures.
- Public service/controller methods need clear single responsibility (constitution: cyclomatic complexity ≤ 10).
- No dead code, commented-out blocks, or stale TODOs in merged code.

### Development Workflow Rules

- Full build: `mvn package` (builds frontend + backend JAR).
- Skip frontend in Maven: `-Dfrontend.skip=true` (requires pre-built `frontend/dist/`).
- Local full stack: `docker compose up --build` or Postgres + `mvn spring-boot:run`.
- Frontend dev: `cd frontend && npm run dev` (port 5173, proxies API).
- Sample data: `POST /api/admin/sample-data` with API key.
- Original requirements live in `specs/001-llm-perf-analytics/` and `.specify/memory/constitution.md` — consult before changing behavior.

### Critical Don't-Miss Rules

- **Never bypass SuccessEnvelope** — frontend expects `response.data.data`; raw responses break the UI.
- **Never expose stack traces** in API error messages — use generic message for 500s.
- **Never add endpoints without API key consideration** — all `/api/**` is authenticated.
- **Never use `ddl-auto: create/update`** — Flyway owns schema; Hibernate validates only.
- **Never store prompts uncompressed** — use existing `GzipStringConverter` path.
- **Never enable open-in-view** — fetch needed associations in service layer.
- **SPA routing:** new frontend routes need `SpaFallbackController` coverage (already handles non-API paths) — use client-side routing only.
- **Cost calculation:** uses `model_pricing` table — add pricing row when supporting new models.
- **Cascade deletes:** Project → Experiment → Iteration → Interaction → ToolCall — deleting parent removes children.
- **N+1 queries prohibited** in production paths (constitution) — use JOIN FETCH or projections in repos for list endpoints.
- **WCAG 2.1 AA** required for UI changes — axe-core included in frontend devDependencies.

---

## Usage Guidelines

**For AI Agents:**
- Read this file and `docs/index.md` before implementing any code.
- Follow ALL rules exactly; when in doubt, prefer the more restrictive option.
- Match existing patterns in neighboring files before introducing new abstractions.
- Update this file if new non-obvious patterns emerge during implementation.

**For Humans:**
- Keep this file lean — only rules agents would miss without reading the codebase.
- Update when stack versions change or new conventions are adopted.
- Remove rules that become obvious as the project matures.

**Last Updated:** 2026-06-18
