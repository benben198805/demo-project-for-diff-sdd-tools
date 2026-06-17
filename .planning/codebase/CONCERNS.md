# Codebase Concerns

**Analysis Date:** 2026-06-17

## Tech Debt

**Hardcoded JDK path in Surefire config:**
- Issue: `pom.xml` Surefire plugin sets `<jvm>` to a macOS-specific Microsoft JDK 21 path
- File: `pom.xml` (maven-surefire-plugin configuration)
- Why: Local dev convenience on author's machine
- Impact: `mvn test` fails on Linux/CI or machines without that exact JDK path
- Fix approach: Remove `<jvm>` override; rely on `JAVA_HOME` or Maven toolchains

**Default credentials in source config:**
- Issue: `application.yml` and `docker-compose.yml` ship with `changeme` DB password and `dev-key-change-in-production` API key
- Files: `src/main/resources/application.yml`, `docker-compose.yml`, `.env.example`
- Why: Demo/quick-start ergonomics
- Impact: Risk of deploying defaults to production unchanged
- Fix approach: Require env vars with no insecure defaults in prod profile; document rotation

**Monolithic ingest payload:**
- Issue: `CreateInteractionRequest` embeds project/experiment/iteration names on every ingest
- File: `api/dto/CreateInteractionRequest.java`, `InteractionService.ingest()`
- Why: Simplifies client upload (single POST creates full hierarchy)
- Impact: Redundant string processing; harder to ingest to existing iteration by ID only
- Fix approach: Add optional ID-based ingest path alongside name-based upsert

## Known Bugs

No explicit TODO/FIXME markers found in source. No confirmed runtime bugs documented in code.

## Security Considerations

**Single shared API key (no per-client auth):**
- Risk: One leaked key grants full API access; no user-level audit trail
- Files: `ApiKeyAuthFilter.java`, `SecurityConfig.java`
- Current mitigation: SHA-256 hash comparison (timing-safe); key via env var in Docker
- Recommendations: Support key rotation, scoped keys, or OAuth for multi-tenant use

**CSRF disabled:**
- Risk: Cross-site request forgery if cookies were used for auth
- File: `SecurityConfig.java` — `csrf(AbstractHttpConfigurer::disable)`
- Current mitigation: Stateless API key in header (not cookie-based) reduces CSRF surface
- Recommendations: Acceptable for API-key SPA pattern; revisit if session auth added

**Admin sample-data endpoint unguarded beyond API key:**
- Risk: Any holder of API key can POST `/api/admin/sample-data` and populate DB
- File: `AdminController.java`
- Current mitigation: Same key protects all `/api/**`
- Recommendations: Separate admin key or role-based authorization for destructive/admin ops

**Frontend API key in client bundle:**
- Risk: `VITE_API_KEY` is embedded in built JS — visible to anyone with browser access
- File: `frontend/src/services/apiClient.ts`
- Current mitigation: Demo-only pattern; SPA and API share key
- Recommendations: For production, use backend-for-frontend session auth or short-lived tokens instead of static client key

## Performance Bottlenecks

**Dashboard aggregation queries:**
- Problem: Multiple aggregation queries per dashboard load (tokens, latency, timeline, tools)
- File: `domain/service/DashboardService.java`
- Cause: No server-side caching; each chart may trigger separate DB work
- Improvement path: Combined query, materialized views, or Redis cache for hot project summaries

**Interaction list with filters:**
- Problem: Paginated list with joins across project/experiment/iteration hierarchy
- File: `domain/service/InteractionQueryService.java`
- Cause: Relational joins on filtered, sorted result sets
- Improvement path: Verify index usage on `projectId` filter paths; consider denormalized columns for list view

## Fragile Areas

**Hierarchy find-or-create in ingest:**
- File: `domain/service/InteractionService.java`
- Why fragile: Multi-entity upsert in one transaction; name normalization must stay consistent across `ProjectService`, `ExperimentService`, `IterationService`
- Common failures: Duplicate name conflicts (409), partial hierarchy if validation order changes
- Safe modification: Add integration test coverage before changing upsert order; keep normalization logic centralized
- Test coverage: `IngestIntegrationTest` covers happy path; limited negative-path coverage

**Maven + frontend dual build pipeline:**
- Files: `pom.xml` (frontend-maven-plugin), `Dockerfile` (separate Node build)
- Why fragile: Two paths to build frontend — Maven plugin vs Docker stage; `frontend.skip` flag easy to misconfigure
- Common failures: Stale `frontend/dist` copied to static resources; Docker build skips tests but must manually copy dist
- Safe modification: Document which build path CI uses; align versions in `pom.xml` and `Dockerfile`

**API key filter vs Spring Security matcher overlap:**
- File: `ApiKeyAuthFilter.java` manually checks `/api/**` while `SecurityConfig` also requires auth
- Why fragile: Duplicate path logic; easy to drift (e.g. new public API path)
- Safe modification: Consolidate public path list in one configuration class

## Scaling Limits

**Single PostgreSQL instance:**
- Current capacity: Suitable for demo/medium telemetry volumes
- Limit: Write-heavy ingest + analytical reads on same DB
- Symptoms at limit: Slow dashboard loads, ingest latency under concurrent uploads
- Scaling path: Read replicas for dashboard queries; partition interactions by project/date

**Embedded static SPA in JAR:**
- Current capacity: Fine for single-team demo
- Limit: Frontend deploy cadence tied to backend releases
- Scaling path: Split frontend to CDN/static hosting with separate API origin

## Dependencies at Risk

**frontend-maven-plugin Node pinning:**
- Risk: Node v20.17.0 pinned in `pom.xml` may lag security patches
- Impact: Dev/build environment drift from Docker Node 20-alpine
- Migration plan: Align Node versions across Maven, Docker, and local dev docs

## Missing Critical Features

**User authentication and multi-tenancy:**
- Problem: No user accounts, org isolation, or RBAC
- Current workaround: Single shared API key
- Blocks: SaaS deployment, per-team data isolation
- Implementation complexity: High (auth provider, tenant scoping, UI login)

**Real-time ingestion streaming:**
- Problem: Batch POST only; no webhook or streaming ingest
- Current workaround: Clients poll or push individual interaction records
- Blocks: High-volume agent telemetry pipelines
- Implementation complexity: Medium

## Test Coverage Gaps

**Frontend E2E:**
- What's not tested: Full browser flow against running backend
- Risk: Routing, API key, and chart integration regressions undetected
- Priority: Medium
- Difficulty: Requires Playwright/Cypress + docker-compose in CI

**Comparison page backend edge cases:**
- What's not tested: Empty iteration sets, single-iteration comparison
- File: `ComparisonService.java` — has unit test but limited edge cases
- Priority: Low
- Difficulty: Low — extend existing unit tests

**Surefire JVM portability:**
- What's not tested: CI may not run unit tests if JDK path missing
- Risk: Broken tests unnoticed on non-macOS dev machines
- Priority: High
- Difficulty: Trivial — remove hardcoded JVM path

---

*Concerns audit: 2026-06-17*
*Update as issues are fixed or new ones discovered*
