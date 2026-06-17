# Feature Research

**Domain:** CSV bulk import and cross-project comparison for LLM performance analytics
**Researched:** 2026-06-17
**Confidence:** HIGH (grounded in PROJECT.md requirements, existing architecture, and industry CSV-import patterns)

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume exist. Missing these = product feels incomplete.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Downloadable sample CSV | Users cannot guess column names, date formats, or hierarchy fields; every analytics import tool documents a canonical template | LOW | Must mirror `CreateInteractionRequest` fields: `project_name`, `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`, plus optional `prompt`, `tools_called`, descriptions |
| File upload from Dashboard | Import is a primary workflow entry point; users expect upload near the data they are analyzing | LOW | Single button + file picker on Dashboard; multipart `POST /api/import/csv` or similar |
| Row-level validation with clear errors | Industry standard (Dromo, Xlork, SaaS import guides): "Import failed" is unacceptable; users need row + column + reason | MEDIUM | Reuse Jakarta validation rules from `CreateInteractionRequest`; return per-row errors in response envelope |
| Partial success (commit valid rows, report bad rows) | Bulk import best practice: don't all-or-nothing on 10k-row files with a few bad timestamps | MEDIUM | Align with `InteractionService.ingest()` per-row; transactional per interaction, not per file |
| Upload result summary | Users need closure: "847 imported, 3 failed" before navigating to Comparison | LOW | Summary DTO: `importedCount`, `failedCount`, `errors[]` with `rowNumber`, `field`, `message` |
| Fixed schema (no surprise columns) | Brownfield constraint: parser must match existing ingest contract; users preparing exports from API docs expect 1:1 mapping | LOW | Header validation on first row; reject unknown required-missing columns early |
| Same entity hierarchy as API ingest | Data must appear in Dashboard, Interactions list, and Comparison without special cases | MEDIUM | Route every valid row through `InteractionService.ingest()` — no parallel schema or shadow tables |
| API key protection on upload | All `/api/**` endpoints already require auth; upload cannot be a backdoor | LOW | Reuse `ApiKeyAuthFilter`; no new security model |
| UTF-8 CSV with standard delimiter | Universal expectation for spreadsheet exports | LOW | Support comma delimiter, optional quoted fields; document encoding in sample file README or column header comment row |
| Imported data visible in project picker | Cross-project comparison is meaningless if imported projects don't appear in existing selectors | LOW | Full persist → projects list via existing `GET /api/projects` |

### Differentiators (Competitive Advantage)

Features that set the product apart. Not required, but valuable.

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| `source_type` column (mine vs external/benchmark) | Distinguishes own telemetry from industry baselines without separate upload flows or wizards | MEDIUM | Column on CSV → `Project.sourceType` enum (`OWN`, `EXTERNAL`); surfaces badge/label in Comparison project dropdown |
| Unified ingest path (CSV = API) | Competitors often have separate "dataset upload" vs "trace ingest" pipelines; one path guarantees metric parity | LOW | Architectural differentiator already decided in PROJECT.md; ensures cost/latency computed identically |
| Immediate cross-project comparison on existing UI | No new comparison screen; imported benchmark projects selectable alongside own project in one session | LOW | Reuse Comparison page iteration multi-select; value is workflow speed, not novel charts |
| Interaction-level granularity for benchmarks | Enables drill-down to individual runs vs competitors' pre-aggregated-only imports | MEDIUM | Deferred by user for aggregated-only, but full-row import is a differentiator vs "upload averages CSV" |
| Single-file mixed import (own + external rows) | One upload can contain both `source_type=own` and `source_type=external` rows, creating multiple projects | LOW | Natural outcome of row-level `source_type`; reduces round-trips vs dual upload buttons |
| Benchmark-ready sample data in repo | Demo seed + sample CSV lowers time-to-first-comparison for eval teams | LOW | Extends existing `SampleDataLoader` pattern with downloadable template |

### Anti-Features (Commonly Requested, Often Problematic)

Features that seem good but create problems.

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| Interactive column mapping wizard | Flexibility for arbitrary CSV shapes from different tools | Conflicts with fixed `CreateInteractionRequest` contract; adds UI complexity and mapping persistence; user explicitly chose column-based fixed schema | Documented sample CSV + downloadable template; reject files with wrong headers up front |
| Pre-aggregated-only CSV (averages per iteration) | Smaller files, easier for benchmark publishers | Cannot drill to interactions, breaks Dashboard timeline/tool charts, requires parallel aggregation schema; user deferred this | Full interaction-row import; aggregations computed by existing query services |
| Ephemeral comparison-only datasets | "Just let me compare without polluting my DB" | Second code path, stale comparisons on refresh, violates single source of truth; user chose full import | Persist via standard ingest; use `source_type=external` for labeling |
| Async background job queue with SSE progress | Handles million-row files, avoids HTTP timeouts | New infrastructure (job table, worker, progress UI) unjustified for demo-scale uploads; over-engineering for MVP | Synchronous parse with streaming reader + batch ingest; add async only if file-size validation proves need |
| Real-time inline error correction UI | Fix cells in-browser without re-upload | Heavy frontend dependency (Dromo-style embed); out of scope for brownfield React app | Return full error list in one response; user fixes CSV locally and re-uploads |
| Auto-detect delimiter/encoding | "Just accept any file" | Ambiguous parsing, silent data corruption (e.g., European decimals, wrong charset) | Require UTF-8 comma-separated; clear error if headers don't match |
| Duplicate-row deduplication by hash | Prevent double-import on re-upload | Requires dedup key design not in current model; interactions have no natural idempotency key in CSV | Document that re-upload creates duplicate interactions; defer idempotency to v1.x |
| Multi-format import (JSON, Parquet, Excel) | Broader compatibility | Parser sprawl, testing matrix explosion; CSV is the agreed interchange format | CSV only for v1; API ingest remains path for programmatic clients |
| Separate upload UI for external vs own data | Clear mental model for two data sources | User rejected dual-button wizard; duplicates flows | Single upload + `source_type` column |
| LLM provider live sync (OpenAI, Anthropic) | Always-fresh benchmarks | Out of scope; platform stores uploaded metrics only | Manual CSV export from provider tools → import |
| Per-user upload permissions / RBAC | Enterprise multi-tenancy | Conflicts with single shared API key model | Retain existing auth; defer multi-user |
| Dedicated new comparison UI | Richer benchmark dashboards | User chose reuse existing Comparison page; doubles maintenance | Extend project selector with `source_type` labels |

## Feature Dependencies

```
[Downloadable Sample CSV]
    └──requires──> [Fixed Schema Definition (CreateInteractionRequest fields)]

[CSV Parser + Validation]
    └──requires──> [Fixed Schema Definition]
    └──requires──> [InteractionService.ingest() reuse]

[Dashboard Upload Button]
    └──requires──> [CSV Import API Endpoint]
                       └──requires──> [CSV Parser + Validation]

[source_type Column]
    └──requires──> [Project.sourceType DB migration]
    └──enhances──> [Cross-Project Comparison UX]

[Cross-Project Comparison]
    └──requires──> [Full Hierarchy Import (project → interaction)]
    └──requires──> [Imported Projects in GET /api/projects]
    └──enhances──> [Existing Comparison Page iteration multi-select]

[Upload Result Summary]
    └──requires──> [Row-level Validation Errors]

[Partial Success Import]
    └──requires──> [Per-row Transaction Boundaries in ingest loop]

[Async Background Import] ──conflicts──> [MVP Simplicity / Single-request UX]
[Column Mapping Wizard] ──conflicts──> [Fixed Schema / source_type Column Approach]
[Pre-aggregated CSV]     ──conflicts──> [Full Interaction Import / Existing Charts]
```

### Dependency Notes

- **CSV Parser requires Fixed Schema Definition:** Headers must be validated against `CreateInteractionRequest` field names before row processing; structural failure should abort before any DB writes.
- **Cross-Project Comparison requires Full Hierarchy Import:** Comparison page selects iterations by ID from persisted projects; ephemeral or aggregated-only data cannot use existing `useComparison` hook without new endpoints.
- **`source_type` requires Project migration:** `Project` entity currently has no source discriminator; CSV column must map to new `source_type` column on `projects` table and `ProjectResponse` DTO.
- **Dashboard Upload requires Import API Endpoint:** Frontend cannot call `InteractionService` directly; needs `POST /api/import/csv` returning `ImportResultResponse`.
- **Partial Success requires per-row transactions:** Each valid row commits independently; invalid rows accumulate errors without rolling back prior valid rows.
- **Async Background Import conflicts with MVP Simplicity:** PROJECT.md targets demo-scale bulk upload from Dashboard; synchronous response with summary is sufficient until file-size limits are hit.

## MVP Definition

### Launch With (v1)

Minimum viable product — aligned with PROJECT.md Active requirements.

- [ ] **Dashboard CSV upload button** — Primary entry point per user workflow; without it, feature is undiscoverable
- [ ] **CSV import API endpoint** — Backend entry for multipart file upload, protected by API key
- [ ] **CSV parser matching `CreateInteractionRequest`** — One row = one interaction; creates project → experiment → iteration → interaction hierarchy
- [ ] **`source_type` column support** — Distinguish `own` vs `external`/`benchmark` projects at import time
- [ ] **Downloadable sample CSV** — Unblocks users and sets format contract; link from upload UI
- [ ] **Row-level validation + error reporting** — Per-row field errors with row numbers; no silent drops
- [ ] **Upload result summary** — Success count, failure count, error list returned to UI
- [ ] **Imported projects selectable on Comparison page** — External/benchmark projects appear in project dropdown with visual distinction; iteration multi-select works unchanged

### Add After Validation (v1.x)

Features to add once core import + comparison workflow is proven.

- [ ] **Downloadable error report CSV** — Export failed rows + error messages for offline fix (trigger: users re-uploading multiple times to find all errors)
- [ ] **File-level structural validation** — Fail fast on missing headers, empty file, or >N MB before parsing rows (trigger: support tickets on malformed uploads)
- [ ] **Import size guardrails** — Max rows per upload, max file size, with clear error (trigger: performance issues on large files)
- [ ] **Project list filtering by `source_type`** — Filter/toggle own vs external in Dashboard and Comparison (trigger: project list clutter)
- [ ] **Idempotent re-import** — Optional `external_id` column for upsert/skip-duplicates (trigger: users accidentally double-importing)
- [ ] **Streaming parse for large files** — Memory-safe `BufferedReader` loop without loading full file (trigger: imports >10k rows)

### Future Consideration (v2+)

Features to defer until product-market fit is established.

- [ ] **Async import jobs with progress** — Background worker, job status polling (why defer: new infra; MVP is synchronous)
- [ ] **Column mapping UI** — For non-standard CSV exports (why defer: conflicts with fixed schema decision)
- [ ] **Pre-aggregated benchmark CSV format** — Iteration-level averages without interaction rows (why defer: explicit out-of-scope in PROJECT.md)
- [ ] **Scheduled / recurring imports** — Cron or webhook-triggered refresh of benchmark data (why defer: no automation requirement)
- [ ] **Multi-format import (JSON, Excel)** — (why defer: CSV-only agreed; API covers programmatic ingest)
- [ ] **Per-user upload audit log** — (why defer: single API key model)
- [ ] **Import rollback / undo** — Delete all entities from an import batch (why defer: no import-batch tracking in v1)

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| CSV parser + `InteractionService.ingest()` reuse | HIGH | MEDIUM | P1 |
| Dashboard upload button + API endpoint | HIGH | LOW | P1 |
| Row-level validation + error reporting | HIGH | MEDIUM | P1 |
| Upload result summary (counts + errors) | HIGH | LOW | P1 |
| Downloadable sample CSV | HIGH | LOW | P1 |
| `source_type` column + Project migration | HIGH | MEDIUM | P1 |
| Imported projects on Comparison page | HIGH | LOW | P1 |
| Partial success (valid rows commit) | HIGH | MEDIUM | P1 |
| Header/schema validation (fail fast) | MEDIUM | LOW | P1 |
| `source_type` badge in Comparison dropdown | MEDIUM | LOW | P2 |
| Downloadable error report CSV | MEDIUM | MEDIUM | P2 |
| File size / row count limits | MEDIUM | LOW | P2 |
| Project list filter by source type | MEDIUM | LOW | P2 |
| Streaming parse for memory safety | MEDIUM | LOW | P2 |
| Idempotent import (`external_id`) | LOW | HIGH | P3 |
| Async background import jobs | LOW | HIGH | P3 |
| Column mapping wizard | LOW | HIGH | P3 |
| Multi-format import | LOW | HIGH | P3 |

**Priority key:**
- P1: Must have for launch (maps 1:1 to PROJECT.md Active requirements)
- P2: Should have, add when possible (quality and scale improvements)
- P3: Nice to have, future consideration (explicitly out of scope or deferred)

## Competitor Feature Analysis

| Feature | LangSmith | Weights & Biases | MLflow | Our Approach |
|---------|-----------|-------------------|--------|--------------|
| CSV dataset import | Native UI + SDK (`upload_csv`) | Artifact-based dataset versioning | Dataset artifact upload | Dashboard CSV upload → same ingest path as REST API |
| Data granularity | Trace/run level | Experiment/run artifacts | Run/metric level | Interaction-level rows matching `CreateInteractionRequest` |
| Benchmark vs own data labeling | Separate datasets/projects | Tags, groups, artifact lineage | Experiment tags/namespaces | `source_type` column on CSV → `Project.sourceType` |
| Cross-run comparison | Evaluation comparison tables | Parallel experiment charts | Run comparison UI | Existing Comparison page (bar/radar/table) with multi-iteration select |
| Import error handling | SDK validation errors | Upload validation on artifacts | Import failure on bad schema | Row-level errors + summary in API response |
| Column mapping | SDK column-to-field mapping | N/A (structured artifacts) | Schema inference | Fixed schema; sample CSV documents columns |
| Async large-file import | Background processing | Async artifact upload | Async logging | Sync for MVP; streaming parse without job queue |
| Cost/token metrics | Built-in per trace | Custom metrics | Logged metrics | Server-computed from `ModelPricingRepository` on ingest |

## Sources

- PROJECT.md — Active requirements, out-of-scope decisions, user workflow (2026-06-17)
- ARCHITECTURE.md — Ingest flow, domain hierarchy, auth, query patterns (2026-06-17)
- `CreateInteractionRequest.java` — Canonical field contract for CSV columns
- Dromo, "How to Validate CSV Imports" — row-level validation, plain-language errors, streaming parse
- Xlork, "10 Best Practices for CSV Data Import" — preview, collect-all-errors, row/column pointers
- Viprasol / techinterview LLD posts — partial success semantics, error report patterns, fail-fast structural validation
- LangSmith vs W&B vs MLflow comparisons (Respan, BetterLink, PE Collective) — dataset import, experiment comparison, granularity patterns

---
*Feature research for: CSV bulk import + cross-project comparison on LLM Performance Analytics Platform*
*Researched: 2026-06-17*
