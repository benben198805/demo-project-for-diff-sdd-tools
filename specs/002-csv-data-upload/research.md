# Research: CSV Data Upload for Project Comparison

**Phase**: 0 — Research & Unknown Resolution  
**Date**: 2026-06-17  
**Feature**: `002-csv-data-upload`

All technical unknowns for this feature are resolved below. The stack inherits from `001-llm-perf-analytics`; research focuses on CSV import patterns and cross-project comparison UX.

---

## D-001: CSV Parsing Library

**Decision**: Apache Commons CSV 1.11.x (`org.apache.commons:commons-csv`).

**Rationale**: Mature, well-tested RFC 4180 parser with header mapping (`CSVFormat.DEFAULT.withFirstRecordAsHeader()`), quoted-field handling (required for JSON in `tools_called` cells), and streaming `CSVParser` over `InputStreamReader` for memory efficiency. Already a standard choice in Spring ecosystems; no custom parser maintenance.

**Alternatives considered**:
- *OpenCSV*: Heavier annotation-driven API; less idiomatic for header-name row mapping.
- *univocity-parsers*: Fast but adds less-common dependency; Commons CSV sufficient for ≤ 5,000 rows.
- *Manual `String.split(",")`*: Rejected — breaks on quoted commas and JSON payloads.

---

## D-002: Upload Transport — Multipart Form

**Decision**: `POST /api/llm-perf-analytics/interaction-csv/upload` as `multipart/form-data` with fields `file` (required) and `defaultProjectName` (optional).

**Rationale**: Standard Spring `@RequestParam MultipartFile` + `@RequestParam(required=false) String defaultProjectName`. Frontend uses Ant Design `Upload` with `customRequest` calling Axios `FormData`. Authenticated via existing `X-API-Key` header (same as all `/api/**` routes).

**Alternatives considered**:
- *Base64 JSON body*: Rejected — inflates payload, poor DX for large files.
- *Separate presigned URL flow*: Over-engineered for internal single-tenant tool.

---

## D-003: Import Orchestration — Reuse `InteractionService.ingest`

**Decision**: Map each valid CSV row to `CreateInteractionRequest` and call `InteractionService.ingest` in a **per-row transaction** (`@Transactional` on `ingest`).

**Rationale**: Guarantees identical derived metrics, gzip prompt storage, hierarchy auto-create, and cost calculation as the REST API path (FR-009, FR-012). Partial import is natural: catch validation/ingest exceptions per row, accumulate errors, continue loop.

**Alternatives considered**:
- *Bulk JDBC insert bypassing service layer*: Rejected — duplicates business logic, violates constitution code-quality principle.
- *Single transaction for entire file*: Rejected — one bad row would roll back all valid rows, violating FR-006.

---

## D-004: Project Name Resolution

**Decision**: For each row: `effectiveProjectName = row.project_name if non-blank else defaultProjectName from form`. If still blank → row error (skip row).

**Rationale**: Matches clarification session answer. Supports single-project uploads (modal default only, no `project_name` column) and multi-project files (per-row names for reference data).

---

## D-005: `tools_called` Deserialization

**Decision**: Parse `tools_called` cell as JSON array using existing Jackson `ObjectMapper`; map elements to `ToolCallRequest` records (`tool_name`, `input_arguments`, `output`, optional `called_at`).

**Rationale**: Aligns with spec FR-005 and existing API DTO shape. Malformed JSON → row-level error with field `tools_called`.

**Alternatives considered**:
- *Pipe-delimited tool names only*: Rejected in clarification — insufficient for platform tool-call detail views.

---

## D-006: Sample CSV Delivery

**Decision**: Static file at `src/main/resources/samples/interaction-import-sample.csv`; served by `GET /api/llm-perf-analytics/interaction-csv/sample` with `Content-Disposition: attachment; filename="llm-interaction-import-sample.csv"`.

**Rationale**: Single source of truth for FR-013–FR-015. Can be validated in integration tests by uploading the same file. No code generation needed.

---

## D-007: Cross-Project Comparison Picker

**Decision**: Add `GET /api/llm-perf-analytics/comparison/iteration-catalog` returning `{ iterationId, projectName, experimentName, iterationName, label }` where `label = "{projectName} / {experimentName} / {iterationName}"`. Comparison page uses Ant Design `Select mode="multiple"` with `optionFilterProp="label"`. Existing `GET /api/comparison?iterationIds=` unchanged.

**Rationale**: Backend comparison service already accepts arbitrary iteration UUIDs across projects. Only the picker was project-scoped. Composite labels disambiguate identical iteration names across projects (e.g., two `"baseline"` iterations).

**Alternatives considered**:
- *Keep cascade selectors, add "Add iteration from another project" button*: More clicks; worse UX for 2-project compare workflow.
- *Extend `IterationMetrics` with project/experiment names*: Unnecessary if picker labels are sufficient for table/chart display; table column updated to show `label` from picker state.

---

## D-008: File-Level Validation Rules

**Decision**:
- Reject before row processing if: not `.csv` extension / wrong content type, empty file, missing any required header column, duplicate header names.
- Row limits: abort with clear error if > 5,000 data rows or file > 10 MB.
- Encoding: UTF-8 only; invalid encoding surfaces as parse error on first bad byte sequence.

**Rationale**: Matches spec FR-008 and assumptions. Header validation in `CsvHeaderValidator` before loop starts.

---

## D-009: Timestamp Parsing

**Decision**: `OffsetDateTime.parse(value)` (ISO-8601). Reject row on `DateTimeParseException`.

**Rationale**: Spec assumption explicitly limits to ISO 8601. Avoids locale ambiguity.

---

## D-010: Upload Job Persistence

**Decision**: **No database table** for upload jobs. `CsvImportResponse` is the ephemeral result returned synchronously.

**Rationale**: Spec lists Upload Job as a logical entity for the import attempt; no requirement for historical audit or resume. Avoids migration scope. If audit is needed later, add `csv_import_jobs` table in a follow-up.

---

## D-011: Frontend Upload Modal Pattern

**Decision**: Ant Design `Modal` + `Upload.Dragger` (or `Upload` with `beforeUpload` returning `false` to prevent auto-upload). `useMutation` from TanStack Query for `POST /api/llm-perf-analytics/interaction-csv/upload`. On success: invalidate `['projects']`, `['interactions']`, `['dashboard']` query keys; show `Alert` summary with per-project counts; link to `/comparison`.

**Rationale**: Consistent with existing dashboard patterns (`EmptyState.showLoadSampleData`). `beforeUpload` validates `.csv` extension client-side (SC-006).

---

## D-012: API Path Namespace

**Decision**: Use project-specific paths under `/api/llm-perf-analytics/` rather than generic REST segments like `/api/imports/csv`:

| Method | Path | Purpose |
|--------|------|---------|
| `POST` | `/api/llm-perf-analytics/interaction-csv/upload` | CSV bulk upload |
| `GET` | `/api/llm-perf-analytics/interaction-csv/sample` | Download sample template |
| `GET` | `/api/llm-perf-analytics/comparison/iteration-catalog` | Cross-project iteration picker |

Existing comparison metrics endpoint remains `GET /api/comparison` (unchanged from `001`).

**Rationale**: Distinct namespace avoids collision with generic import/upload routes and makes the LLM performance analytics domain explicit in the URL. Controller base mapping: `@RequestMapping("/api/llm-perf-analytics/interaction-csv")`.

**Alternatives considered**:
- *`/api/imports/csv`*: Rejected — too generic; explicit requirement for special-purpose paths.
- *`/api/v2/interactions/import`*: Rejected — versioning not needed; still generic.
