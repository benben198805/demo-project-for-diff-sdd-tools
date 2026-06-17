# Project Research Summary

**Project:** LLM Performance Analytics — CSV Import & Cross-Project Comparison
**Domain:** CSV bulk import for LLM interaction telemetry (brownfield Spring Boot 3.3 + React 18)
**Researched:** 2026-06-17
**Confidence:** HIGH

## Executive Summary

This milestone extends an existing LLM Performance Analytics Platform with CSV bulk import and cross-project comparison. Research confirms the feature should be built as a **thin adapter** on the existing `InteractionService.ingest()` path — not a parallel persistence or parsing pipeline. Users upload telemetry CSVs from the Dashboard; the server parses rows into `CreateInteractionRequest`, persists via the same hierarchy logic as the REST API, and surfaces imported projects (including external benchmarks) on the existing Comparison page.

The recommended stack adds **one runtime dependency** (Apache Commons CSV 1.14.1) and **zero frontend packages**, reusing Ant Design Upload, Axios FormData, React Query mutations, Jakarta Validation, and API key auth. The architecture splits concerns into `CsvParser` (stateless parsing), `ImportService` (orchestration + error aggregation), and `ImportController` (multipart HTTP), with `source_type` stored at the **project** level to distinguish own vs external benchmark data.

Key risks are operational and data-quality rather than architectural: memory blow-up on large files, Excel encoding/BOM issues, locale-sensitive date parsing, partial-failure UX, and the Comparison page's single-project cascade blocking true cross-project benchmarking. Mitigations are streaming parse, UTF-8/BOM handling, strict ISO-8601 dates, per-row transactions with structured error envelopes, and extending Comparison UX for multi-project iteration selection. A composite uniqueness strategy for `(normalised_name, source_type)` is required to prevent benchmark data merging into user projects.

## Key Findings

### Recommended Stack

See [STACK.md](./STACK.md) for full analysis.

Add exactly one new dependency: **Apache Commons CSV 1.14.1** for RFC 4180–aware streaming parse. Reuse existing Spring Boot Web `MultipartFile`, Jakarta Bean Validation, Jackson `ObjectMapper` for optional JSON columns, and `InteractionService.ingest()` per valid row. Frontend uses Ant Design `Upload` with `customRequest` posting Axios `FormData` (omit default `Content-Type` so the browser sets multipart boundary). Raise `spring.servlet.multipart.max-file-size` above Boot's 1 MB default to ~10 MB.

**Core technologies:**
- **Apache Commons CSV 1.14.1** — server-side CSV parsing — header-based column access, streaming iterator, maps cleanly to `CreateInteractionRequest` without annotation magic
- **Spring Boot Web `MultipartFile`** — upload endpoint — already on classpath; no new starter; auto-configured multipart
- **Ant Design Upload + Axios FormData** — Dashboard file picker — already in stack; progress UI, `accept=".csv"`, same `X-API-Key` auth as `/api/**`

**Explicitly avoid:** Spring Batch, Jackson CSV, Papa Parse (client-side), PostgreSQL `COPY`, base64-in-JSON, manual `String.split(",")`.

### Expected Features

See [FEATURES.md](./FEATURES.md) for full analysis.

**Must have (table stakes):**
- Downloadable sample CSV — users cannot guess column names, date formats, or hierarchy fields
- Dashboard file upload — primary workflow entry point near analytics data
- Row-level validation with clear errors — row + column + reason; no silent "import failed"
- Partial success — commit valid rows, report bad rows; don't all-or-nothing on large files
- Upload result summary — `importedCount`, `failedCount`, `errors[]` before navigating to Comparison
- Fixed schema aligned with `CreateInteractionRequest` — header validation; reject unknown/missing columns early
- Same entity hierarchy as API ingest — data appears in Dashboard, Interactions, Comparison without special cases
- API key protection and imported projects in project picker — no auth backdoor; comparison requires persisted projects

**Should have (competitive):**
- `source_type` column (`own` vs `external`) — distinguish benchmarks without dual upload flows
- Unified ingest path (CSV = API) — metric parity with competitors who split dataset vs trace pipelines
- External project badges in Comparison dropdown — visual distinction for benchmark projects
- Single-file mixed import — one upload can contain both own and external rows

**Defer (v2+):**
- Async background import jobs with progress — unjustified for demo-scale uploads
- Column mapping wizard — conflicts with fixed schema decision
- Pre-aggregated-only CSV — breaks drill-down and existing charts
- Idempotent re-import / `external_id` column — no natural dedup key in v1; document append-only behavior
- Multi-format import (JSON, Excel, Parquet) — CSV-only agreed

### Architecture Approach

See [ARCHITECTURE.md](./ARCHITECTURE.md) for full analysis.

CSV import is a thin adapter: parse → map to `CreateInteractionRequest` → `InteractionService.ingest()`. No parallel schema, no duplicate cost/latency logic. `source_type` flows through `ProjectService` at find-or-create time, not per interaction row.

**Major components:**
1. **CsvParser** (`domain/import_/`) — stream CSV, validate headers, map rows to `CsvInteractionRow`; no DB access
2. **ImportService** — orchestrate parse loop, call `ingest()` per row, collect errors, return `ImportResultResponse`; no class-level `@Transactional`
3. **ImportController** — `POST /api/import/csv` multipart + `GET /api/import/sample.csv`; same API-key auth
4. **CsvUpload + useCsvImport** (frontend) — Dashboard upload button, React Query mutation, cache invalidation on success
5. **Project.sourceType** — Flyway V3 migration; `OWN` / `EXTERNAL` enum; exposed on `ProjectResponse`

### Critical Pitfalls

See [PITFALLS.md](./PITFALLS.md) for full analysis.

1. **Loading entire CSV into memory** — use streaming `CSVParser` over `InputStreamReader`; enforce max file/row limits; never wrap whole file in one `@Transactional`
2. **CSV encoding and BOM corruption** — require UTF-8; strip BOM from first header; normalize header names before column matching
3. **Locale-sensitive date parsing** — accept only ISO-8601 with offset via `OffsetDateTime.parse()`; reject ambiguous formats like `06/17/2026`
4. **Partial failure handling** — per-row or chunked transactions; return structured `rowErrors[]` with 1-based line numbers; cap error array for large files
5. **Comparison page single-project constraint** — UI cascades project → experiment → iterations within one project; must extend for cross-project iteration selection to deliver core value
6. **Name normalization collisions across `source_type`** — `normalised_name` is globally unique today; same name with different `source_type` merges into one project unless composite key or namespacing is added

## Implications for Roadmap

Based on research, suggested phase structure:

### Phase 1: Project Source Metadata
**Rationale:** `source_type` is a schema/DTO change that blocks correct import mapping and Comparison labeling; name-collision strategy must be decided before first import.
**Delivers:** Flyway V3 (`projects.source_type`), `ProjectSourceType` enum, `ProjectResponse.sourceType`, `ProjectService.findOrCreate` extensions, composite uniqueness decision.
**Addresses:** `source_type` column support, imported projects in project picker.
**Avoids:** `source_type` stored but never surfaced (Pitfall 6); name normalization collisions (Pitfall 8).

### Phase 2: CSV Parser & Import Service
**Rationale:** Core import logic testable without HTTP; all parsing/validation pitfalls concentrated here.
**Delivers:** `CsvParser`, `CsvInteractionRow`, `ImportService`, unit tests with fixture CSVs; streaming parse, encoding/BOM handling, ISO date parsing, chunked/per-row commits, error envelope.
**Uses:** Apache Commons CSV 1.14.1, Jakarta Validation, `InteractionService.ingest()`.
**Implements:** Adapter pattern, partial-success batch, ingest parity with REST.
**Avoids:** Memory blow-up (P1), encoding/BOM (P2), date parsing (P3), partial failure (P5), parallel ingest logic (P11), file size bomb (P10).

### Phase 3: Import API & Sample File
**Rationale:** Exposes Phase 2 logic via HTTP; sample CSV sets format contract.
**Delivers:** `ImportController`, `ImportResultResponse`, `resources/samples/interaction-import-sample.csv`, integration tests (`MockMultipartFile`).
**Uses:** `MultipartFile`, multipart config (10 MB), API key filter.
**Addresses:** CSV import API endpoint, downloadable sample CSV, API key protection.
**Avoids:** Default 1 MB multipart limit; client-only size checks.

### Phase 4: Dashboard Upload UI
**Rationale:** End-to-end vertical slice; user-facing entry point per PROJECT.md workflow.
**Delivers:** `CsvUpload`, `importService.ts`, `useCsvImport`, wired into `Dashboard.tsx`; upload summary, sample download link, disable double-submit.
**Addresses:** Dashboard CSV upload button, upload result summary, row-level error display.
**Avoids:** CSV injection in error UI (P9); double-click duplicate imports (P4).

### Phase 5: Cross-Project Comparison UX
**Rationale:** Backend import alone does not deliver core value; Comparison page must allow selecting iterations across projects.
**Delivers:** External badges on project dropdown, multi-project iteration picker (or baseline/candidate slots), verify `/api/comparison?iterationIds=...` with cross-project IDs.
**Addresses:** Imported projects selectable on Comparison page, `source_type` visual distinction.
**Avoids:** Comparison single-project constraint (Pitfall 7); "looks done but isn't" on comparison integration.

### Phase 6: Hardening & Verification
**Rationale:** Production-ready edge cases and documentation after happy path works.
**Delivers:** File/row limits documented, partial-failure integration tests, re-upload behavior documented, REST vs CSV parity test, README update.
**Addresses:** Import size guardrails (v1.x), encoding/date fixture coverage.
**Avoids:** Duplicate imports without documented policy (P4); JSON/tool column silent drops (P12).

### Phase Ordering Rationale

- **Phase 1 first** because `source_type` affects schema, uniqueness, API responses, and Comparison UX — parsing cannot correctly label external projects without it.
- **Phases 2 → 3 → 4** form the critical path for a testable vertical slice: logic → HTTP → UI.
- **Phase 5 can parallel Phase 4** once Phase 1 ships (only needs `ProjectResponse.sourceType`), but must complete before milestone sign-off.
- **Phase 6 last** because hardening tests require working import and comparison flows.
- Grouping avoids building upload UI before parser exists, and avoids declaring import "done" without Comparison UX changes.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 1:** Composite uniqueness strategy (`(normalised_name, source_type)` vs namespacing vs name prefix) — schema migration impact needs explicit decision in discuss-phase.
- **Phase 5:** Comparison UX redesign — current single-project cascade is a known blocker; needs UI-SPEC or discuss-phase for multi-project iteration selection pattern.

Phases with standard patterns (skip research-phase):
- **Phase 2:** Apache Commons CSV + Jakarta Validation — well-documented, established patterns.
- **Phase 3:** Spring `MultipartFile` upload — Spring guide patterns, existing auth filter.
- **Phase 4:** Ant Design Upload + React Query mutation — mirrors existing `dashboardService` / `useDashboard` conventions.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Verified against pom.xml, Boot 3.3 docs, Commons CSV 1.14.1 release; only one new dependency |
| Features | HIGH | Grounded in PROJECT.md requirements and industry CSV import patterns (Dromo, Xlork) |
| Architecture | HIGH | Aligns with existing layered monolith, `InteractionService.ingest()` contract, codebase conventions |
| Pitfalls | HIGH | Brownfield-specific risks identified from CONCERNS.md, entity model, and Comparison.tsx constraints |

**Overall confidence:** HIGH

### Gaps to Address

- **Composite project uniqueness:** Decide during Phase 1 planning whether to add `(normalised_name, source_type)` unique constraint, internal namespacing, or temporary name-prefix strategy.
- **Comparison UX pattern:** Phase 5 needs explicit UI design for multi-project iteration selection — backend likely already supports cross-project iteration IDs.
- **Idempotency policy:** Document append-only re-upload behavior for MVP; defer `external_id` upsert to v1.x unless users hit duplicate pain early.
- **`tools_called` JSON in CSV:** MVP can omit complex nested JSON column; defer to follow-up if benchmark exports require tool-call metrics.

## Sources

### Primary (HIGH confidence)
- `.planning/PROJECT.md` — requirements, constraints, out-of-scope decisions
- `.planning/codebase/ARCHITECTURE.md` — existing ingest flow, layered monolith
- `CreateInteractionRequest.java` — canonical CSV column contract
- [Apache Commons CSV 1.14.1](https://commons.apache.org/proper/commons-csv/changes.html) — parser version and API
- [Spring Boot 3.3 MultipartProperties](https://docs.enterprise.spring.io/spring-boot/3.3/api/java/org/springframework/boot/autoconfigure/web/servlet/MultipartProperties.html) — default size limits
- [Ant Design Upload](https://ant.design/components/upload) — `customRequest`, progress, accept

### Secondary (MEDIUM confidence)
- Dromo / Xlork CSV import best practices — row-level validation, partial success, error reporting patterns
- LangSmith / W&B / MLflow feature comparisons — dataset import and comparison UX benchmarks
- OWASP CSV injection guidance — formula prefix on downloadable error exports

### Tertiary (LOW confidence)
- Scale thresholds for Spring Batch vs streaming parse (~50k rows) — community consensus; validate with load test if imports exceed 10k rows

---
*Research completed: 2026-06-17*
*Ready for roadmap: yes*
