# Coding Conventions

**Analysis Date:** 2026-06-17

## Naming Patterns

**Java files:**
- PascalCase for classes and records: `InteractionDetailResponse`, `GlobalExceptionHandler`
- camelCase for methods and fields
- Package naming: reverse-domain + layer (`com.llmanalytics.api.controller`)
- Request/response DTOs suffixed: `*Request`, `*Response`, `*Params`

**TypeScript/React files:**
- PascalCase for components: `InteractionsList.tsx`, `ProjectSelector.tsx`
- camelCase for functions, hooks, services: `useDashboard.ts`, `apiClient.ts`
- Types/interfaces in `frontend/src/types/api.ts` — PascalCase names matching API DTOs

**Database:**
- snake_case table/column names in Flyway migrations
- `normalised_name` columns for case-insensitive uniqueness

## Code Style

**Java formatting:**
- Checkstyle enforced via `checkstyle.xml` on `mvn verify` (`failsOnError: false`)
- 4-space indentation (standard Java)
- Constructor injection preferred over field injection in controllers/services

**TypeScript formatting:**
- Prettier — `npm run format` in frontend (`prettier --write src`)
- ESLint — `npm run lint` with TypeScript ESLint + react-hooks + jsx-a11y plugins

**Records vs classes:**
- Java DTOs often Java records (immutable API contracts)
- Lombok `@RequiredArgsConstructor` on controllers/services with `final` dependencies

## Import Organization

**Java:**
- Standard Java package order: `com.llmanalytics.*`, then third-party, then `java.*`/`jakarta.*`
- No wildcard imports in reviewed controller/service files

**TypeScript:**
- React imports first, then third-party (antd, react-query), then local relative imports
- Type-only imports use `import type` where applicable (`apiClient.ts`)

## Error Handling

**Backend patterns:**
- Domain exceptions: `EntityNotFoundException`, `DuplicateNameException` in `domain/service/exception/`
- Controllers do not catch — delegated to `GlobalExceptionHandler`
- Validation via Jakarta annotations + `@Valid` on request bodies
- Generic catch-all logs and returns sanitized 500 message

**Frontend patterns:**
- Axios response interceptor wraps API errors with `ErrorEnvelope`
- `unwrap()` helper extracts `SuccessEnvelope.data` for typed responses
- React Query hooks rely on thrown errors for error UI states

## Logging

**Framework:**
- SLF4J via Lombok `@Slf4j`
- Used primarily in `GlobalExceptionHandler` for unhandled exceptions
- Spring Security logging at WARN in `application.yml`

**Patterns:**
- No verbose logging in happy-path service methods
- Error-level logging on unexpected exceptions only

## Comments

**When to comment:**
- Minimal inline comments — code is largely self-documenting
- SQL migrations include section headers (`-- Projects`, `-- Interactions`)
- README documents spec-kit workflow, not inline in code

**Javadoc:**
- Sparse — public API documented via REST semantics and DTO field names

## Function Design

**Java services:**
- `@Transactional` at service class or method level for writes
- Private helper methods for mapping entities to DTOs within services
- Repository access isolated to service layer (controllers never touch repositories)

**React components:**
- Lazy-loaded page components in `App.tsx` with Suspense fallback
- Custom hooks encapsulate React Query keys and fetch logic
- Presentational chart components receive typed props from pages

## Module Design

**Backend layering rules:**
- Controllers → services → repositories (strict one-way)
- DTOs live in `api.dto`, entities in `domain.model` — no entity exposure in API
- Config/security in `config`, seeding in `infra`

**Frontend structure:**
- Pages compose hooks + components; hooks call services
- Shared project selection via `ProjectContext` provider
- API types centralized in `types/api.ts`

**API response contract:**
- All successful JSON responses use `{ "data": T }` envelope (`SuccessEnvelope`)
- Errors use `{ "error": code, "message": "...", "fieldErrors": [...] }` shape

---

*Convention analysis: 2026-06-17*
*Update when patterns change*
