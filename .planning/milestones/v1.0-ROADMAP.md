# Roadmap: LLM Performance Analytics — CSV Import & Cross-Project Comparison

## Overview

This milestone extends the existing LLM Performance Analytics Platform with CSV bulk import and cross-project comparison. Users upload interaction telemetry from the Dashboard; the server parses rows into the same project → experiment → iteration → interaction hierarchy as the REST API, labels projects as own or external via `source_type`, and surfaces imported benchmark data on the existing Comparison page. Work proceeds in five MVP phases: schema foundation, import logic, HTTP API, Dashboard upload UI, and cross-project comparison UX.

## Phases

**Phase Numbering:**

- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [x] **Phase 1: Project Source Metadata** - Add `source_type` to projects schema, service layer, and API responses (completed 2026-06-17)
- [x] **Phase 2: CSV Parser & Import Service** - Streaming CSV parse, validation, and orchestrated ingest with partial success (completed 2026-06-17)
- [x] **Phase 3: Import API & Sample File** - Multipart upload endpoint, sample CSV download, integration tests (completed 2026-06-17)
- [x] **Phase 4: Dashboard Upload UI** - Dashboard file picker, upload feedback, sample link, cache invalidation (completed 2026-06-18)
- [x] **Phase 5: Cross-Project Comparison UX** - External project badges and multi-project iteration selection (completed 2026-06-18)

## Phase Details

### Phase 1: Project Source Metadata

**Goal**: Persist and expose `source_type` on projects so own and external/benchmark data remain distinct throughout import and comparison.
**Mode:** mvp
**Depends on**: Nothing (first phase)
**Requirements**: DATA-01, DATA-02, DATA-03, DATA-04
**Success Criteria** (what must be TRUE):

  1. User's projects and external benchmark projects are stored with distinct `OWN` or `EXTERNAL` source types
  2. Project list API returns `sourceType` so the frontend can label projects without extra calls
  3. Same project name with different `source_type` creates separate projects (no incorrect merge)
  4. `ProjectService.findOrCreate` accepts source type from the ingest path for future CSV rows

**Plans**: 3 plans
Plans:
**Wave 1**

- [x] 01-01: Flyway V3 migration — `projects.source_type` column and `ProjectSourceType` enum

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 01-02: Composite uniqueness strategy — `(normalised_name, source_type)` and `ProjectService` extensions

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 01-03: `ProjectResponse.sourceType` — expose on `GET /api/projects` DTO

### Phase 2: CSV Parser & Import Service

**Goal**: Parse and validate CSV rows into `CreateInteractionRequest` objects and ingest via existing `InteractionService.ingest()` with partial success and structured errors.
**Mode:** mvp
**Depends on**: Phase 1
**Requirements**: IMP-02, IMP-03, IMP-04, IMP-05, IMP-06, IMP-07, IMP-08
**Success Criteria** (what must be TRUE):

  1. Each valid CSV row creates the full project → experiment → iteration → interaction hierarchy via `ingest()`
  2. Files with missing required headers are rejected before any rows are processed
  3. Invalid rows do not roll back previously imported valid rows in the same upload
  4. Import result includes `importedCount`, `failedCount`, and per-row errors with row number, field, and message
  5. Parser streams CSV without loading the full file into memory and enforces configurable max file size (~10 MB)

**Plans**: 3 plans
Plans:
**Wave 1**

- [x] 02-01: `CsvParser` + `CsvInteractionRow` — Apache Commons CSV, header validation, ISO-8601 dates, UTF-8/BOM handling

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 02-02: `ImportService` — per-row ingest orchestration, error aggregation, no class-level `@Transactional`

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 02-03: Unit tests — fixture CSVs for valid rows, header rejection, partial success, and date validation

### Phase 3: Import API & Sample File

**Goal**: Expose CSV import and sample download over HTTP with API key protection and multipart configuration.
**Mode:** mvp
**Depends on**: Phase 2
**Requirements**: IMP-01, DOC-01, DOC-02
**Success Criteria** (what must be TRUE):

  1. User can upload a UTF-8 CSV via `POST /api/import/csv` (multipart, API key protected)
  2. User can download a sample CSV demonstrating the expected column format
  3. Sample CSV includes example rows for both `source_type=own` and `source_type=external` data
  4. Integration tests verify multipart upload returns structured import results

**Plans**: 3 plans
Plans:
**Wave 1**

- [x] 03-01: `ImportController` + `ImportResultResponse` — `POST /api/import/csv` endpoint

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 03-02: Sample CSV resource + `GET /api/import/sample.csv` download endpoint

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 03-03: Integration tests + multipart size config (~10 MB)

### Phase 4: Dashboard Upload UI

**Goal**: Add Dashboard CSV upload with progress feedback, result summary, sample download link, and immediate data refresh.
**Mode:** mvp
**UI hint**: yes
**Depends on**: Phase 3
**Requirements**: UI-01, UI-02, UI-03, UI-04, UI-05
**Success Criteria** (what must be TRUE):

  1. Dashboard displays an Upload CSV button with file picker accepting `.csv` files
  2. Upload shows progress/status while importing and displays success/failure summary when complete
  3. Upload UI provides a link to download the sample CSV template
  4. Row-level API errors are displayed with row numbers so users can fix their CSV locally
  5. Successful upload invalidates React Query caches so Dashboard and project lists reflect new data immediately

**Plans**: 3 plans

Plans:

- [x] 04-01: `importService.ts` + `useCsvImport` — Axios FormData mutation with API key auth
- [x] 04-02: `CsvUpload` component — Ant Design Upload, progress, result summary, error list
- [x] 04-03: Wire into `Dashboard.tsx` — sample download link, double-submit guard, cache invalidation

### Phase 5: Cross-Project Comparison UX

**Goal**: Enable users to compare iterations from their own project against imported external/benchmark projects on the existing Comparison page.
**Mode:** mvp
**Depends on**: Phase 1 (source metadata), Phase 4 (imported data available)
**Requirements**: CMP-01, CMP-02, CMP-03
**Success Criteria** (what must be TRUE):

  1. User can select iterations from their own project and from imported external/benchmark projects on the Comparison page
  2. Comparison page project dropdown visually distinguishes external/benchmark projects from own projects
  3. Cross-project iteration comparison renders bar chart, radar chart, and metrics table correctly

**Plans**: 3 plans

Plans:

- [x] 05-01: External project badges — label `EXTERNAL` projects in Comparison project dropdown
- [x] 05-02: Multi-project iteration selection — extend UX beyond single-project cascade
- [x] 05-03: Cross-project verification — confirm `/api/comparison?iterationIds=...` with mixed project IDs

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3 → 4 → 5

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. Project Source Metadata | 3/3 | Complete    | 2026-06-17 |
| 2. CSV Parser & Import Service | 3/3 | Complete    | 2026-06-17 |
| 3. Import API & Sample File | 3/3 | Complete   | 2026-06-17 |
| 4. Dashboard Upload UI | 3/3 | Complete    | 2026-06-18 |
| 5. Cross-Project Comparison UX | 3/3 | Complete    | 2026-06-18 |
