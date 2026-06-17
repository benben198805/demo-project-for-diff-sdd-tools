# Architecture Research

**Domain:** CSV bulk import for LLM interaction telemetry in a Spring Boot + React monolith
**Researched:** 2026-06-17
**Confidence:** HIGH

## Standard Architecture

### System Overview

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         React SPA (Dashboard)                            │
├─────────────────────────────────────────────────────────────────────────┤
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────────────────────┐   │
│  │ CsvUpload    │  │ useCsvImport │  │ importService (multipart)    │   │
│  │ (rc-upload)  │──│ React Query  │──│ POST /api/import/csv         │   │
│  └──────────────┘  └──────────────┘  └──────────────┬───────────────┘   │
├──────────────────────────────────────────────────────┼──────────────────┤
│                    Spring Boot API Layer             │                  │
├──────────────────────────────────────────────────────┼──────────────────┤
│  ┌──────────────────────────────────────────────────▼───────────────┐   │
│  │ ImportController  — multipart handler, auth, response envelope    │   │
│  └──────────────────────────────┬──────────────────────────────────┘   │
│                                 │                                        │
│  ┌──────────────────────────────▼──────────────────────────────────┐   │
│  │ ImportService     — batch orchestration, row errors, summary    │   │
│  └──────────────┬───────────────────────────────┬────────────────────┘   │
│                 │                               │                        │
│  ┌──────────────▼──────────────┐   ┌───────────▼────────────────────┐   │
│  │ CsvParser                     │   │ InteractionService.ingest()    │   │
│  │ stream → CsvInteractionRow    │──▶│ (existing write path)          │   │
│  └──────────────────────────────┘   └───────────┬────────────────────┘   │
├──────────────────────────────────────────────────┼──────────────────────┤
│                    Domain / Persistence           │                      │
│  ┌──────────────┐  ┌─────────────┐  ┌───────────▼────────────────────┐  │
│  │ Project      │  │ Experiment  │  │ Interaction + ToolCall           │  │
│  │ + source_type│  │ Iteration   │  │ (unchanged hierarchy)            │  │
│  └──────────────┘  └─────────────┘  └──────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────────┘
```

The import feature is a **thin adapter** on top of the existing ingest path. No parallel persistence model, no duplicate cost/latency logic. CSV is parsed into the same `CreateInteractionRequest` shape the REST API already accepts; `InteractionService.ingest()` remains the single write contract.

### Component Responsibilities

| Component | Responsibility | Typical Implementation |
|-----------|----------------|----------------------|
| **CsvParser** | Read CSV stream, validate headers, map each row to a typed record; surface parse-level errors (malformed dates, missing required columns) | Stateless class in `domain.import_`; Apache Commons CSV; no DB access |
| **ImportService** | Orchestrate file import: invoke parser, convert rows to `CreateInteractionRequest`, apply `source_type` to project metadata, call `ingest()` per row, collect row-level failures, return aggregate result | `@Service` without class-level `@Transactional` so each `ingest()` commits independently |
| **ImportController** | Accept `multipart/form-data` file upload, enforce size limits, delegate to `ImportService`, wrap in `SuccessEnvelope` | `@RestController` at `/api/import`; same API-key auth as `/api/interactions` |
| **InteractionService** | Unchanged core: find-or-create hierarchy, compute derived metrics, persist interaction + tool calls | Existing `ingest(CreateInteractionRequest)` — extend only if project `source_type` must flow through ingest |
| **ProjectService** | Find-or-create project; set/read `source_type` on first creation | Extend `findOrCreate` with optional `ProjectSourceType` parameter |
| **CsvUpload (Dashboard UI)** | File picker, upload progress, display success/error summary, link to sample CSV | Ant Design `Upload` (`rc-upload`); lives on Dashboard header toolbar |
| **importService.ts / useCsvImport** | HTTP multipart POST, React Query mutation, invalidate project/dashboard caches on success | Mirrors existing `dashboardService.ts` + hook pattern |

## Recommended Project Structure

```
src/main/java/com/llmanalytics/
├── api/
│   ├── controller/
│   │   └── ImportController.java          # POST /api/import/csv, GET /api/import/sample.csv
│   └── dto/
│       ├── ImportResultResponse.java      # successCount, errorCount, errors[]
│       ├── CsvRowError.java               # rowNumber, field, message
│       └── CsvInteractionRow.java         # parsed row before mapping to CreateInteractionRequest
├── domain/
│   ├── import_/
│   │   ├── CsvParser.java                 # header map, row iterator, type coercion
│   │   ├── CsvColumn.java                 # enum of expected header names (snake_case)
│   │   └── ImportService.java             # batch loop, error aggregation
│   ├── model/
│   │   ├── Project.java                   # + sourceType field
│   │   └── ProjectSourceType.java         # OWN, EXTERNAL enum
│   └── service/
│       ├── InteractionService.java        # optional: ingest(req, sourceType) overload
│       └── ProjectService.java            # findOrCreate(name, desc, sourceType)
└── resources/
    ├── db/migration/
    │   └── V3__add_project_source_type.sql
    └── samples/
        └── interaction-import-sample.csv  # served by sample endpoint

frontend/src/
├── components/
│   └── CsvUpload/
│       ├── CsvUpload.tsx                  # Upload button + result modal/drawer
│       └── CsvUpload.test.tsx
├── hooks/
│   └── useCsvImport.ts                    # useMutation → importService
├── services/
│   └── importService.ts                   # uploadCsv(file), downloadSample()
└── pages/
    └── Dashboard/
        └── Dashboard.tsx                  # mount CsvUpload in header row
```

### Structure Rationale

- **`domain/import_/`:** Keeps CSV-specific parsing out of `InteractionService`. The trailing underscore avoids Java keyword clash with `import`. Parser and orchestrator are co-located because they share column definitions.
- **`api/dto/` for import responses:** Follows existing pattern (`CreateInteractionRequest`, `SuccessEnvelope`) — import DTOs stay at API boundary; domain uses `CsvInteractionRow` internally.
- **`resources/samples/`:** Sample CSV ships with the JAR; controller streams it for download — no frontend hardcoding of format.
- **Frontend component, not page:** Upload is an action on Dashboard, not a new route. Comparison page stays read-only; it benefits from imported data via existing project list API.

## Architectural Patterns

### Pattern 1: Adapter on Existing Ingest Path

**What:** CSV import translates external tabular data into `CreateInteractionRequest` and delegates to `InteractionService.ingest()`.
**When to use:** Always — PROJECT.md constraint: "reuse `InteractionService.ingest()` or equivalent logic — no parallel schema."
**Trade-offs:** (+) Single source of truth for cost/latency/hierarchy logic; (+) imported rows identical to API-ingested rows in DB. (−) Per-row overhead vs bulk JDBC; acceptable for expected upload sizes (hundreds–low thousands of rows).

**Example:**
```java
// ImportService — one row, one transaction (via InteractionService)
for (ParsedRow row : parser.parse(file.getInputStream())) {
    try {
        CreateInteractionRequest req = row.toCreateInteractionRequest();
        projectService.ensureSourceType(req.projectName(), row.sourceType());
        interactionService.ingest(req);
        successCount++;
    } catch (Exception e) {
        errors.add(new CsvRowError(row.lineNumber(), e.getMessage()));
    }
}
```

### Pattern 2: Partial-Success Batch with Row Error Report

**What:** Continue processing after individual row failures; return HTTP 200 with `{ successCount, errorCount, errors[] }` when at least one row succeeds; HTTP 422 when entire file is invalid (bad headers, empty file, all rows fail validation).
**When to use:** Bulk CSV where users fix and re-upload only bad rows.
**Trade-offs:** (+) Better UX for large files; (+) matches PROJECT.md "success count, validation errors for bad rows". (−) Not atomic — user must understand partial imports. Mitigate with clear UI summary.

### Pattern 3: Project-Level `source_type` (Not Per-Interaction)

**What:** CSV column `source_type` is metadata on `Project`, set at find-or-create time during import.
**When to use:** Distinguish "my project" vs "external benchmark" for Comparison page filtering/badges.
**Trade-offs:** (+) One column per row stays simple for multi-row files spanning same project; (+) aligns with comparison UX (select projects, not interactions). (−) Mixed `source_type` values for the same `project_name` in one file — reject or warn on conflict (first row wins, log warning on mismatch).

**Example:**
```java
public enum ProjectSourceType { OWN, EXTERNAL }

// CSV values (case-insensitive): own|mine|user → OWN; external|benchmark|third_party → EXTERNAL
```

### Pattern 4: Frontend Service + Hook (Existing Convention)

**What:** `importService.uploadCsv(file)` called from `useCsvImport` mutation; on success invalidate `['projects']`, `['dashboard', ...]` query keys.
**When to use:** All new API integrations in this codebase.
**Trade-offs:** (+) Consistent with `dashboardService` / `useDashboard`; (+) easy to test. No new state library needed.

## Data Flow

### CSV Upload Request Flow

```
User selects CSV on Dashboard
    ↓
CsvUpload → importService.uploadCsv(FormData)
    ↓
POST /api/import/csv  (multipart, API key header)
    ↓
ImportController → ImportService.importFile(MultipartFile)
    ↓
CsvParser.parse(InputStream) → List<CsvInteractionRow>
    ↓
For each row:
    ├─ Map source_type → ProjectSourceType
    ├─ ProjectService.ensureSourceType(projectName, sourceType)  [on find-or-create]
    ├─ CsvInteractionRow.toCreateInteractionRequest()
    └─ InteractionService.ingest(request)
           ├─ ProjectService.findOrCreate(projectName, projectDescription)
           ├─ ExperimentService.findOrCreate(...)
           ├─ IterationService.findOrCreate(...)
           ├─ compute latency, tokens/sec, estimatedCost
           └─ persist Interaction + ToolCalls
    ↓
ImportResultResponse { successCount, errorCount, errors[] }
    ↓
Dashboard shows summary; React Query refetches projects + charts
```

### `source_type` Column → Project Metadata

| CSV `source_type` value | `ProjectSourceType` | UI treatment |
|-------------------------|---------------------|--------------|
| `own`, `mine`, `user` | `OWN` | Default label in project dropdown |
| `external`, `benchmark`, `third_party` | `EXTERNAL` | Badge "External" on Comparison project select |
| (missing on row) | `OWN` | Default for backward-compatible rows |
| (invalid value) | — | Row error; row skipped |

**Persistence:** Flyway `V3__add_project_source_type.sql` adds `source_type VARCHAR(20) NOT NULL DEFAULT 'OWN'` to `projects`. `ProjectService.findOrCreate` sets `source_type` only when **creating** a new project. If project already exists, `ensureSourceType` validates consistency (same `source_type` on subsequent rows) but does not overwrite — prevents accidental relabeling of API-ingested projects.

**API ingest path:** `POST /api/interactions` continues to default new projects to `OWN` (no `source_type` in `CreateInteractionRequest` required). CSV is the only path that sets `EXTERNAL` unless API is extended later.

**Comparison page:** `ProjectResponse` gains `sourceType` field; dropdown `options` render `p.name` with optional `(External)` suffix or Ant Design `Tag`. No new comparison API — existing `/api/projects` + iteration selection works once external projects are persisted.

### CSV Column Mapping

Headers use **snake_case** aligned with API/DB naming. Required columns match `CreateInteractionRequest` `@NotNull` / `@NotBlank` fields plus `source_type`.

| CSV column | Maps to | Notes |
|------------|---------|-------|
| `source_type` | `Project.sourceType` | Via `ProjectService`, not `CreateInteractionRequest` |
| `project_name` | `projectName` | Required |
| `project_description` | `projectDescription` | Optional |
| `experiment_name` | `experimentName` | Required |
| `experiment_description` | `experimentDescription` | Optional |
| `iteration_name` | `iterationName` | Required |
| `iteration_description` | `iterationDescription` | Optional |
| `model` | `model` | Required |
| `prompt` | `prompt` | Optional |
| `tokens_in` | `tokensIn` | Required, ≥ 0 |
| `tokens_out` | `tokensOut` | Required, ≥ 0 |
| `started_at` | `startedAt` | ISO-8601 offset datetime |
| `ended_at` | `endedAt` | ISO-8601; must be ≥ `started_at` |
| `response_metadata` | `responseMetadata` | Optional JSON string → `Map` |
| `tools_called` | `toolsCalled` | Optional JSON array string → `List<ToolCallRequest>` |

Tool-call JSON in CSV is deferred to a follow-up if complex; v1 can omit `tools_called` column (empty list) and add in a later phase.

### State Management

```
Server: stateless; imported rows in PostgreSQL (same as API ingest)
Client: React Query cache
    ↓ (on import success)
Invalidate ['projects'], ['dashboard', filters], ['experiments', projectId]
    ↓
Dashboard charts refresh for selected project
Comparison page sees new external projects in dropdown
```

## Recommended Phase Build Order

Phases are ordered so each delivers a testable vertical slice without blocking dependencies.

| Phase | Scope | Delivers | Depends on |
|-------|-------|----------|------------|
| **1 — Project source metadata** | Flyway V3, `ProjectSourceType` enum, `Project` entity + `ProjectResponse.sourceType`, `ProjectService` extensions | DB column + API exposes source type on project list | — |
| **2 — CSV parser & import service** | `CsvParser`, `CsvInteractionRow`, `ImportService`, unit tests with fixture CSVs | Core import logic callable from tests; no HTTP yet | Phase 1 |
| **3 — Import API & sample file** | `ImportController`, `ImportResultResponse`, `resources/samples/interaction-import-sample.csv`, integration tests | `POST /api/import/csv`, `GET /api/import/sample.csv` | Phase 2 |
| **4 — Dashboard upload UI** | `CsvUpload`, `importService.ts`, `useCsvImport`, wire into `Dashboard.tsx` | End-to-end upload from browser with feedback | Phase 3 |
| **5 — Comparison UX polish** | External badge on project select, optional filter toggle "Show external only" | Users can distinguish benchmark projects when comparing | Phase 1 (can parallel with 4) |
| **6 — Hardening & docs** | File size limits, empty-file handling, README update, k6/manual test notes | Production-ready edge cases | Phases 3–4 |

**Critical path:** 1 → 2 → 3 → 4. Phase 5 is UX-only and can ship after first successful import.

## Scaling Considerations

| Scale | Architecture Adjustments |
|-------|--------------------------|
| 0–1k rows per upload | Current design (per-row `ingest()`) is sufficient |
| 1k–10k rows | Add configurable batch size; consider `@Async` import with job ID + polling endpoint |
| 10k+ rows / concurrent uploads | Queue-based import (Spring `@Async` or external worker); stream parser without loading full file to memory |

### Scaling Priorities

1. **First bottleneck:** Synchronous HTTP request timeout on large files. Mitigate with `spring.servlet.multipart.max-file-size` (e.g. 10MB) and document row limits in sample CSV README.
2. **Second bottleneck:** N+1 find-or-create per row. Acceptable at MVP scale; optimize later with in-memory project/experiment/iteration cache keyed by normalised name within a single import session.

## Anti-Patterns

### Anti-Pattern 1: Parallel Import Persistence Path

**What people do:** New `csv_interactions` staging table or separate bulk-insert SQL bypassing `InteractionService`.
**Why it's wrong:** Duplicates cost/latency logic; comparison and dashboard queries miss imported data or show inconsistent metrics.
**Do this instead:** Map every row to `CreateInteractionRequest` → `InteractionService.ingest()`.

### Anti-Pattern 2: Whole-File Single Transaction

**What people do:** `@Transactional` on `ImportService.importFile()` wrapping all rows.
**Why it's wrong:** One bad row rolls back entire upload; poor UX for large benchmark CSVs.
**Do this instead:** No transaction on `ImportService`; let each `ingest()` commit independently; return partial success summary.

### Anti-Pattern 3: `source_type` on Every Interaction Row

**What people do:** Add `source_type` column to `interactions` table.
**Why it's wrong:** Redundant — source is a property of the project being compared; wastes storage and complicates queries.
**Do this instead:** Store on `projects.source_type`; validate consistency per `project_name` within a file.

### Anti-Pattern 4: Upload UI on Comparison Page

**What people do:** Add import wizard to Comparison page.
**Why it's wrong:** Violates PROJECT.md decision — upload on Dashboard, compare on Comparison.
**Do this instead:** Dashboard `CsvUpload` only; Comparison consumes imported projects via existing selectors.

## Integration Points

### External Services

| Service | Integration Pattern | Notes |
|---------|---------------------|-------|
| None at runtime | — | CSV files are user-provided exports; no live LLM provider integration |

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| ImportController ↔ ImportService | Direct injection | Controller handles HTTP only; no parsing in controller |
| ImportService ↔ CsvParser | Method call, `InputStream` in | Parser is pure; easy to unit test without Spring context |
| ImportService ↔ InteractionService | `ingest()` per row | Do not fork ingest logic |
| ImportService ↔ ProjectService | `ensureSourceType()` before ingest | Handles CSV-only metadata not in `CreateInteractionRequest` |
| CsvUpload ↔ REST API | Multipart via Axios | Reuse `apiClient` with `Content-Type: multipart/form-data` |
| Dashboard ↔ ProjectContext | Query invalidation | After import, refresh project list so selector includes new external projects |

### Dependency Addition

| Library | Purpose | Justification |
|---------|---------|---------------|
| `org.apache.commons:commons-csv` | CSV parsing | Standard, lightweight, no Spring coupling; not in pom.xml today |

## Sources

- `.planning/PROJECT.md` — requirements, constraints, key decisions
- `.planning/codebase/ARCHITECTURE.md` — existing layered monolith, ingest flow
- `InteractionService.java` — authoritative write path for interaction ingest
- `CreateInteractionRequest.java` — field contract for CSV column alignment
- `Project.java` / `V1__init_schema.sql` — current schema (no `source_type` yet)

---
*Architecture research for: CSV bulk import & cross-project comparison*
*Researched: 2026-06-17*
