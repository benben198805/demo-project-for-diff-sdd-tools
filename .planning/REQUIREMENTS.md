# Requirements: CSV Import & Cross-Project Comparison

**Defined:** 2026-06-17
**Core Value:** Users can upload CSV files (with a clear sample format) to import their project and external benchmark data, then compare performance metrics side-by-side without manual API calls.

## v1 Requirements

### Data Model & Source Labeling

- [x] **DATA-01**: Project entity stores `source_type` (`OWN` or `EXTERNAL`) to distinguish user's project data from external/benchmark imports
- [x] **DATA-02**: User can import CSV rows with a `source_type` column value of `own` or `external`/`benchmark` and projects are created with the matching source type
- [x] **DATA-03**: Imported projects appear in `GET /api/projects` with `sourceType` exposed on the response DTO
- [x] **DATA-04**: Same project name with different `source_type` does not incorrectly merge into one project (composite uniqueness or namespacing)

### CSV Import Backend

- [x] **IMP-01**: User can upload a UTF-8 comma-separated CSV file via `POST /api/import/csv` (multipart, API key protected)
- [x] **IMP-02**: Each valid CSV row creates the full hierarchy (project → experiment → iteration → interaction) via existing `InteractionService.ingest()` logic
- [x] **IMP-03**: CSV columns match `CreateInteractionRequest` fields: `project_name`, `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`, plus optional fields (`prompt`, descriptions, `tools_called`, `source_type`)
- [x] **IMP-04**: Parser validates CSV headers on first row and rejects files with missing required columns before processing rows
- [x] **IMP-05**: Parser accepts only ISO-8601 timestamps with offset for `started_at` and `ended_at`
- [x] **IMP-06**: Valid rows commit independently; invalid rows do not roll back previously imported rows in the same upload (partial success)
- [x] **IMP-07**: Import response returns `importedCount`, `failedCount`, and per-row errors with row number, field, and message
- [x] **IMP-08**: Server parses CSV with streaming reader (no full-file memory load) and enforces configurable max file size (~10 MB)

### Sample & Documentation

- [x] **DOC-01**: User can download a sample CSV (`GET /api/import/sample.csv` or static resource) demonstrating the expected column format
- [x] **DOC-02**: Sample CSV includes example rows for both `source_type=own` and `source_type=external` data

### Dashboard Upload UI

- [x] **UI-01**: Dashboard displays an Upload CSV button with file picker accepting `.csv` files
- [x] **UI-02**: Upload shows progress/status while importing and displays success/failure summary when complete
- [x] **UI-03**: Upload UI provides a link to download the sample CSV template
- [x] **UI-04**: Upload errors from the API are displayed with row numbers so users can fix their CSV locally
- [x] **UI-05**: Successful upload invalidates React Query caches so Dashboard and project lists reflect new data immediately

### Cross-Project Comparison

- [x] **CMP-01**: User can select iterations from their own project and from imported external/benchmark projects on the Comparison page
- [x] **CMP-02**: Comparison page project dropdown visually distinguishes external/benchmark projects (badge or label) from own projects
- [x] **CMP-03**: Cross-project iteration comparison renders existing bar chart, radar chart, and metrics table correctly

## v2 Requirements

Deferred to future release. Tracked but not in current roadmap.

### Import Quality & Scale

- **IMP-09**: User can download an error report CSV containing failed rows and error messages
- **IMP-10**: Import enforces max row count per upload with clear error message
- **IMP-11**: User can filter project list by `source_type` on Dashboard and Comparison pages
- **IMP-12**: Idempotent re-import via optional `external_id` column (skip or upsert duplicates)

### Automation

- **IMP-13**: Async background import with job status polling for very large files

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| Pre-aggregated-only CSV (iteration averages without interaction rows) | User chose full import matching API granularity; breaks existing charts |
| Column mapping wizard | Fixed schema with sample CSV; conflicts with brownfield ingest contract |
| Ephemeral comparison-only datasets | User chose full persist; single source of truth |
| Multi-format import (JSON, Excel, Parquet) | CSV-only for v1; REST API covers programmatic ingest |
| Dual upload buttons (separate own vs external flows) | User chose `source_type` column in CSV |
| Dedicated new comparison UI | Reuse existing Comparison page |
| Live LLM provider integration | Platform stores uploaded metrics only |
| Per-user upload permissions / RBAC | Single shared API key model retained |
| Import rollback / undo batch | No import-batch tracking in v1 |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| DATA-01 | Phase 1: Project Source Metadata | Complete |
| DATA-02 | Phase 1: Project Source Metadata | Complete |
| DATA-03 | Phase 1: Project Source Metadata | Complete |
| DATA-04 | Phase 1: Project Source Metadata | Complete |
| IMP-02 | Phase 2: CSV Parser & Import Service | Complete |
| IMP-03 | Phase 2: CSV Parser & Import Service | Complete |
| IMP-04 | Phase 2: CSV Parser & Import Service | Complete |
| IMP-05 | Phase 2: CSV Parser & Import Service | Complete |
| IMP-06 | Phase 2: CSV Parser & Import Service | Complete |
| IMP-07 | Phase 2: CSV Parser & Import Service | Complete |
| IMP-08 | Phase 2: CSV Parser & Import Service | Complete |
| IMP-01 | Phase 3: Import API & Sample File | Complete |
| DOC-01 | Phase 3: Import API & Sample File | Complete |
| DOC-02 | Phase 3: Import API & Sample File | Complete |
| UI-01 | Phase 4: Dashboard Upload UI | Complete |
| UI-02 | Phase 4: Dashboard Upload UI | Complete |
| UI-03 | Phase 4: Dashboard Upload UI | Complete |
| UI-04 | Phase 4: Dashboard Upload UI | Complete |
| UI-05 | Phase 4: Dashboard Upload UI | Complete |
| CMP-01 | Phase 5: Cross-Project Comparison UX | Complete |
| CMP-02 | Phase 5: Cross-Project Comparison UX | Complete |
| CMP-03 | Phase 5: Cross-Project Comparison UX | Complete |

**Coverage:**

- v1 requirements: 21 total
- Mapped to phases: 21
- Unmapped: 0 ✓

**Phase summary:**
| Phase | Requirements | Count |
|-------|--------------|-------|
| 1. Project Source Metadata | DATA-01, DATA-02, DATA-03, DATA-04 | 4 |
| 2. CSV Parser & Import Service | IMP-02, IMP-03, IMP-04, IMP-05, IMP-06, IMP-07, IMP-08 | 7 |
| 3. Import API & Sample File | IMP-01, DOC-01, DOC-02 | 3 |
| 4. Dashboard Upload UI | UI-01, UI-02, UI-03, UI-04, UI-05 | 5 |
| 5. Cross-Project Comparison UX | CMP-01, CMP-02, CMP-03 | 3 |

---
*Requirements defined: 2026-06-17*
*Last updated: 2026-06-17 after roadmap creation*
