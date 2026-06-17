# Phase 3: Import API & Sample File - Research

**Researched:** 2026-06-18
**Domain:** Spring Boot multipart HTTP endpoints exposing Phase 2 ImportService
**Confidence:** HIGH

<user_constraints>
## User Constraints (from PROJECT.md + Phase 2 outcomes)

**CRITICAL:** No CONTEXT.md — decisions from PROJECT.md, REQUIREMENTS.md, `.planning/research/`.

### Locked Decisions
- **Same API key auth** as existing `/api/**` endpoints (`X-API-Key` header via `ApiKeyAuthFilter`)
- **SuccessEnvelope wrapper** for JSON responses (matches InteractionController, ProjectController)
- **POST /api/import/csv** multipart upload delegates to `ImportService.importCsv(InputStream)`
- **GET /api/import/sample.csv** serves bundled sample resource (not hardcoded in frontend)
- **Sample CSV** must include rows with `source_type=own` and `source_type=external`
- **Multipart limit ~10 MB** — align `spring.servlet.multipart.*` with `app.import.max-file-size-bytes`

### Claude's Discretion
- DTO naming: `ImportResultResponse` + `ImportRowErrorResponse` in `api.dto` (map from domain `ImportResult`)
- HTTP status: 200 OK for import with partial failures vs 207 — recommend 200 with counts in body (matches import summary UX)
- Sample file path: `src/main/resources/samples/interaction-import-sample.csv`
- Content-Type for sample download: `text/csv; charset=utf-8`

### Deferred Ideas (OUT OF SCOPE)
- Dashboard upload UI — Phase 4
- Async import job polling — v2
- Error report CSV download — v2
</user_constraints>

<research_summary>
## Summary

Phase 3 wraps Phase 2's `ImportService` in HTTP. `ImportController` at `/api/import` exposes multipart `POST /csv` and resource `GET /sample.csv`. API DTOs translate domain `ImportResult`/`ImportRowError` to JSON field names (`importedCount`, `failedCount`, `errors[]`). Spring Boot multipart limits must exceed default 1 MB. Integration tests use `@SpringBootTest` + `MockMvc` + `MockMultipartFile` following `IngestIntegrationTest` patterns with Testcontainers PostgreSQL.

**Primary recommendation:** Wave 1 — controller + DTOs + POST; Wave 2 — sample resource + GET; Wave 3 — multipart config + integration tests.
</research_summary>

<existing_code>
## Phase 2 Dependencies

| Symbol | Location |
|--------|----------|
| ImportService.importCsv | domain.import_.ImportService |
| ImportResult | domain.import_.ImportResult |
| ImportRowError | domain.import_.ImportRowError |
| CsvColumn headers | domain.import_.CsvColumn |

## Controller Patterns

| Pattern | Example |
|---------|---------|
| SuccessEnvelope.of(data) | InteractionController.create |
| @ResponseStatus(CREATED) | POST interactions |
| X-API-Key header | IngestIntegrationTest, ApiKeyAuthFilter |
| /api/** authenticated | SecurityConfig |
</existing_code>

<phase_plan_sketch>
| Plan | Wave | Delivers |
|------|------|----------|
| 03-01 | 1 | ImportController POST /api/import/csv, ImportResultResponse DTOs |
| 03-02 | 2 | sample CSV resource, GET /api/import/sample.csv |
| 03-03 | 3 | multipart config, ImportIntegrationTest |
</phase_plan_sketch>

---
*Phase: 03-import-api-sample-file*
*Research complete — ready for planning*
