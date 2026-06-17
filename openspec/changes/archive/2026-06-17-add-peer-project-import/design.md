## Context

The LLM Analytics platform stores performance data in a hierarchy: **Project → Experiment → Iteration → Interaction**. Data enters today via `POST /api/interactions` (single record) or `POST /api/admin/sample-data` (demo seed). The Comparison page compares iterations within the same experiment using `GET /api/comparison`.

Users need to import **another project's** data from CSV and compare it against their **home project** without writing API integration code. The domain terms **peer project** (the other project) and **cross-project comparison** (home vs peer) are the agreed business vocabulary for new API paths.

Existing `InteractionService.ingest()` already handles hierarchy auto-creation, derived metrics, and validation — bulk CSV import should delegate to it row-by-row.

## Goals / Non-Goals

**Goals:**

- Provide `POST /api/peer-projects/import` accepting `multipart/form-data` with a CSV file
- Provide `GET /api/peer-projects/import-template` returning a documented sample CSV
- Parse CSV rows into `CreateInteractionRequest` and persist via existing ingest pipeline
- Return an import summary: rows succeeded, rows failed, per-row errors, projects/experiments/iterations touched
- Provide `GET /api/cross-project-comparison` accepting `homeIterationIds` and `peerIterationIds` (each ≥ 1, combined ≥ 2)
- Update Comparison page UX: home project selector (reuse header context), peer project import + iteration pickers, charts/table
- Validate CSV before or during import with clear error messages (row number, column, reason)

**Non-Goals:**

- Renaming or removing existing `GET /api/comparison` (same-experiment iteration compare stays)
- Renaming `POST /api/interactions` to `performance-runs` (future change)
- Real-time streaming ingest
- Excel (.xlsx) support in v1
- Automatic deduplication of identical rows
- Cross-instance sync between deployments

## Decisions

### D-1: Reuse `InteractionService.ingest` for each CSV row

**Choice:** Map each valid CSV row to `CreateInteractionRequest` and call `ingest()` in a transactional batch per file.

**Rationale:** Inherits validation, gzip prompt storage, pricing lookup, hierarchy auto-create, and 409 duplicate handling without duplicating logic.

**Alternatives:** Raw JDBC bulk insert (faster but skips business rules); async job queue (overkill for v1 file sizes).

### D-2: CSV column schema aligned with `CreateInteractionRequest`

**Required columns:** `project_name`, `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`

**Optional columns:** `project_description`, `experiment_description`, `iteration_description`, `prompt`, `tools_called` (JSON array string)

**Rationale:** Matches existing ingest contract; users can export from spreadsheets. Dates MUST be ISO-8601 (`2026-06-01T10:00:00Z`).

### D-3: Home project merge when names match (not strict rejection)

**Choice:** `POST /api/peer-projects/import` accepts an optional `homeProjectId` form field. When provided:

- Rows whose `project_name` normalises to the **home project's name** are ingested **into the home project** (new experiments, iterations, and interactions under the existing home project).
- Rows whose `project_name` normalises to a **different** name create or merge a **peer project** (standard ingest behaviour).

Import MUST NOT reject rows solely because `project_name` matches the home project — that case is intentional enrichment of the home project with additional data.

**Rationale:** Users may upload a CSV that includes runs for their current project alongside another project's runs in one file, or upload supplementary data explicitly targeting the home project.

**Mitigation:** Import response includes `projectsAffected` and `homeProjectRowsImported` counts; UI success message distinguishes home vs peer rows when both are present.

### D-4: Dedicated controllers and paths

| Endpoint | Controller |
|---|---|
| `POST /api/peer-projects/import` | `PeerProjectController` |
| `GET /api/peer-projects/import-template` | `PeerProjectController` |
| `GET /api/cross-project-comparison` | `CrossProjectComparisonController` |

**Rationale:** Business-meaningful URLs; avoids overloading `InteractionController` or `ProjectController`.

**Alternatives:** Single `ImportController` — rejected; loses peer-project semantics.

### D-5: Cross-project comparison delegates to `ComparisonService`

**Choice:** `CrossProjectComparisonController` validates `homeIterationIds` + `peerIterationIds`, merges ID lists, calls existing `ComparisonService.compare(allIds)`, and annotates response with `role: home | peer` per iteration.

**Rationale:** Reuses aggregate queries; only API contract and response enrichment are new.

**Alternatives:** Separate queries per project and merge in memory — unnecessary duplication.

### D-6: Frontend upload placement

**Choice:** Primary upload entry on **Comparison page** ("Import peer project") plus **import template download** link. Secondary: mention in Dashboard empty state.

**Rationale:** Upload is tightly coupled to compare workflow; Comparison page already has project/experiment/iteration selectors.

**Flow:** Upload CSV → success toast with summary → auto-refresh project list → user selects peer iterations alongside home iterations → cross-project charts render.

### D-7: Client-side preview (optional v1-lite)

**Choice:** v1 may parse first N rows client-side for preview before POST, but server is source of truth for validation.

**Rationale:** Faster feedback; server still validates everything on import.

### D-8: Import response shape

```json
{
  "rowsTotal": 10,
  "rowsImported": 9,
  "rowsFailed": 1,
  "homeProjectRowsImported": 3,
  "errors": [{ "row": 5, "message": "ended_at must be after started_at" }],
  "projectsAffected": ["My Bot", "Peer Support Bot"],
  "interactionCount": 9
}
```

### D-9: CSV parsing library

**Choice:** OpenCSV or Apache Commons CSV on backend; UTF-8 with BOM tolerance.

**Rationale:** Standard Spring ecosystem; avoid hand-rolled parsing.

### D-10: Hard row limit of 1000 data rows (v1)

**Choice:** Reject imports exceeding **1000 data rows** (excluding header) with HTTP 413 and a message stating the v1 limit.

**Rationale:** Keeps request latency predictable; sufficient for typical comparison datasets.

**Alternatives:** Soft warning only — rejected; unbounded files risk timeouts.

## Risks / Trade-offs

| Risk | Mitigation |
|---|---|
| Large CSV blocks HTTP request | Hard 1000-row limit; HTTP 413 above limit |
| Home project name in CSV confuses users | Response splits `homeProjectRowsImported` vs peer counts; UI message clarifies merge into home |
| `tools_called` JSON in CSV is error-prone in Excel | Optional column; document in template; v1 tests cover escaped JSON |
| Users confuse `/api/comparison` vs `/api/cross-project-comparison` | Comparison page uses cross-project endpoint when peer iterations selected; help text in UI |
| Partial import leaves half the file in DB | Document behaviour; errors array shows failed rows; no auto-rollback of successful rows (same as row-by-row ingest) |

## Migration Plan

1. Deploy backend endpoints (additive, no breaking changes)
2. Deploy frontend Comparison page updates
3. Existing integrators unaffected (`/api/interactions`, `/api/comparison` unchanged)
4. Rollback: hide UI upload button; endpoints can remain unused

## Resolved Questions

- **Row limit:** Hard cap of **1000 data rows** per import in v1 (HTTP 413 when exceeded).
- **Home project name match:** Do **not** reject. When `homeProjectId` is provided and a row's `project_name` matches the home project, ingest that row **into the home project** as additional experiments/iterations/interactions.
