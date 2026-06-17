# Phase 2: CSV Parser & Import Service - Research

**Researched:** 2026-06-18
**Domain:** Streaming CSV parse → `CreateInteractionRequest` → `InteractionService.ingest()` with partial success
**Confidence:** HIGH

<user_constraints>
## User Constraints (from PROJECT.md + Phase 1 outcomes)

**CRITICAL:** No CONTEXT.md from `/gsd-discuss-phase` — locked decisions sourced from PROJECT.md, REQUIREMENTS.md, and `.planning/research/`.

### Locked Decisions
- **Reuse `InteractionService.ingest(req, sourceType)`** — Phase 1 added overload; no parallel persistence path
- **CSV columns map to `CreateInteractionRequest`** — snake_case headers; required fields match Jakarta validation on the record
- **Partial success** — valid rows commit independently; invalid rows do not roll back prior rows in same upload (IMP-06)
- **Header rejection before row processing** — missing required columns fail the entire file (IMP-04)
- **ISO-8601 with offset only** for `started_at` / `ended_at` (IMP-05)
- **Streaming parse** — no full-file memory load; ~10 MB max upload (IMP-08)
- **Apache Commons CSV 1.14.1** — single new runtime dependency (`.planning/research/STACK.md`)
- **Project `source_type` from CSV column** — values `own` / `external` / `benchmark` map to `ProjectSourceType.OWN` / `EXTERNAL`; default `OWN` when column absent or blank

### Claude's Discretion
- Package name for import code: `com.llmanalytics.domain.import_` (research convention) vs `com.llmanalytics.domain.csv`
- Whether `tools_called` / `response_metadata` JSON columns are parsed in Phase 2 or deferred (recommend: parse if present, null if blank)
- Internal result type naming: `ImportResult` in domain vs `ImportResultResponse` in api.dto (recommend: domain `ImportResult` + row error record; Phase 3 wraps for HTTP)
- Max file size enforcement location: `CsvParser` byte counter vs `ImportService` wrapper stream

### Deferred Ideas (OUT OF SCOPE)
- `ImportController`, multipart HTTP, sample CSV download — Phase 3
- Dashboard upload UI — Phase 4
- Async/background import — v2 (IMP-13)
- Error report CSV download — v2 (IMP-09)
</user_constraints>

<research_summary>
## Summary

Phase 2 implements the server-side CSV import pipeline without HTTP. A streaming `CsvParser` (Apache Commons CSV 1.14.1) reads UTF-8 input, validates headers once, maps each row to a typed `CsvInteractionRow`, and yields row-level parse errors. `ImportService` converts valid rows to `CreateInteractionRequest`, resolves `ProjectSourceType` from the optional `source_type` column, and calls `InteractionService.ingest(req, sourceType)` per row inside a **non-transactional** service so each successful ingest commits independently.

Phase 1 already provides `InteractionService.ingest(CreateInteractionRequest, ProjectSourceType)` and composite `(normalised_name, source_type)` uniqueness — Phase 2 does not touch schema or Flyway.

**Primary recommendation:** Add `commons-csv:1.14.1`, implement `CsvParser` + `CsvInteractionRow` in wave 1, `ImportService` + `ImportResult` in wave 2, fixture-based unit tests in wave 3. Enforce max bytes via configurable `app.import.max-file-size-bytes` (default 10485760).
</research_summary>

<standard_stack>
## Standard Stack

| Library | Version | Purpose |
|---------|---------|---------|
| Apache Commons CSV | 1.14.1 | RFC 4180 streaming parser, header map |
| Spring Boot Validation | 3.3.5 | Reuse `Validator` on mapped `CreateInteractionRequest` |
| Jackson ObjectMapper | (Boot) | Parse optional JSON columns (`tools_called`, `response_metadata`) |
| JUnit 5 + AssertJ + Mockito | (Boot) | Parser and service unit tests |

No new frontend or database dependencies.
</standard_stack>

<architecture>
## Component Design

```
InputStream (UTF-8)
    → CsvParser.parse(stream)
        → header validation (fail fast)
        → Iterator<ParsedRow | RowParseError>
    → ImportService.importCsv(stream)
        → for each valid row: toCreateInteractionRequest()
        → interactionService.ingest(req, sourceType)
        → aggregate ImportResult(importedCount, failedCount, errors[])
```

### Required CSV headers (snake_case, case-insensitive match after trim)
`project_name`, `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`

### Optional headers
`project_description`, `experiment_description`, `iteration_description`, `prompt`, `source_type`, `tools_called`, `response_metadata`

### source_type mapping
| CSV value | ProjectSourceType |
|-----------|-------------------|
| (absent/blank) | OWN |
| own | OWN |
| external, benchmark | EXTERNAL |
| other | row error |

### Date parsing
`OffsetDateTime.parse(value)` only — reject bare local datetimes.

### BOM handling
Strip `\uFEFF` from first header cell after read.

### Partial success pattern
`ImportService` must NOT have class-level `@Transactional`. `InteractionService` retains `@Transactional` — each `ingest()` is one commit. Catch exceptions per row, append to `ImportRowError(rowNumber, field, message)`, continue.
</architecture>

<pitfalls>
## Phase 2 Pitfalls (from PITFALLS.md)

1. **Full-file memory load** — use `CSVParser.parse(Reader)` iterator, never `getBytes()` on whole file
2. **BOM corrupts first header** — strip before column map
3. **Locale date parsing** — ISO-8601 + offset only via `OffsetDateTime.parse`
4. **Class-level @Transactional on ImportService** — rolls back all rows on one failure
5. **Missing header tests** — must reject file before any ingest call
</pitfalls>

<existing_code>
## Existing Code to Reuse

| File | Relevance |
|------|-----------|
| `CreateInteractionRequest.java` | Target DTO shape for row mapping |
| `InteractionService.java` | `ingest(req, ProjectSourceType)` write path |
| `ProjectSourceType.java` | OWN / EXTERNAL enum |
| `IngestIntegrationTest.java` | Testcontainers + ingest patterns |
| `InteractionServiceTest.java` | Mockito patterns for ingest with sourceType |
| `SampleDataLoader.java` | Example `CreateInteractionRequest` construction |
</existing_code>

<phase_plan_sketch>
## Suggested Plan Split (3 plans, 3 waves)

| Plan | Wave | Delivers |
|------|------|----------|
| 02-01 | 1 | commons-csv dep, `CsvParser`, `CsvInteractionRow`, header/date/BOM handling |
| 02-02 | 2 | `ImportService`, `ImportResult`, `ImportRowError`, per-row ingest orchestration |
| 02-03 | 3 | Unit tests + CSV fixtures (valid, bad header, partial success, bad dates) |
</phase_plan_sketch>

---
*Phase: 02-csv-parser-import-service*
*Research complete — ready for planning*
