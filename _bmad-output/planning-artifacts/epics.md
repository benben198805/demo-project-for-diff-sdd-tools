---
stepsCompleted:
  - step-01-validate-prerequisites
  - step-02-design-epics
  - step-03-create-stories
  - step-04-final-validation
inputDocuments:
  - _bmad-output/project-context.md
  - docs/index.md
  - docs/api-contracts-backend.md
  - docs/data-models-backend.md
  - docs/architecture-backend.md
  - docs/architecture-frontend.md
  - specs/001-llm-perf-analytics/spec.md
  - User feature request (CSV upload for project comparison)
---

# spec-kit-spring-react-demo - Epic Breakdown

## Overview

This document provides the complete epic and story breakdown for the **CSV Data Import & Comparison** feature on the LLM Performance Analytics Platform. It decomposes requirements into implementable stories for brownfield development against the existing Spring Boot + React codebase.

**Feature intent:** Allow users to upload CSV files containing their LLM interaction performance data, import it into a selected project, and compare that data side-by-side with existing platform data (e.g., sample/demo project) using the existing Comparison and Dashboard views.

## Requirements Inventory

### Functional Requirements

```
FR1: The system SHALL provide a documented CSV file format for bulk interaction import, aligned with existing interaction ingest fields (project, experiment, iteration, model, tokens, timestamps, optional prompt and tool calls).
FR2: The system SHALL provide a downloadable sample CSV file that demonstrates the correct format with realistic example rows.
FR3: Users SHALL be able to upload a CSV file via the web UI to import interaction records into a selected project.
FR4: The system SHALL parse and validate each CSV row, reporting row-level errors (line number, field, message) without silently dropping failed rows.
FR5: Valid CSV rows SHALL be imported using the existing Project → Experiment → Iteration → Interaction hierarchy with **create-or-merge by project_name** (new project created, existing project merged via findOrCreate).
FR6: The import API SHALL return a summary: total rows, successful imports, failed rows with error details.
FR7: After import, imported interactions SHALL appear in the Interactions list, Dashboard charts, and Comparison view for the target project.
FR8: Users SHALL be able to compare iterations from their imported project against iterations from other projects (e.g., sample data) in the existing Comparison page.
FR9: The upload UI SHALL show clear success/failure feedback including counts and downloadable error report for failed rows.
FR10: Users SHALL be able to download the sample CSV from the UI without requiring API authentication for the static template file.
```

### NonFunctional Requirements

```
NFR1: CSV import endpoint SHALL require X-API-Key authentication like all /api/** routes.
NFR2: CSV parsing SHALL handle UTF-8 encoding and standard CSV quoting/escaping.
NFR3: Import response time SHALL remain reasonable for files up to 1,000 rows (target: complete within 30 seconds at p95 on local/docker deployment).
NFR4: UI SHALL use Ant Design components and match existing Layout/navigation patterns.
NFR5: UI error messages SHALL be human-readable with no stack traces (constitution compliance).
NFR6: Import SHALL be idempotent-safe per row — duplicate interaction identity is not required; each row creates a new interaction record.
NFR7: All new backend code SHALL follow SuccessEnvelope response pattern and GlobalExceptionHandler error handling.
NFR8: Schema changes (if any) SHALL use Flyway migrations only; ddl-auto remains validate.
NFR9: Unit and controller tests SHALL cover happy path, validation failures, and partial import scenarios.
NFR10: Frontend tests SHALL cover upload success and error display using Vitest + Testing Library mocks.
```

### Additional Requirements

```
- Reuse existing InteractionService.ingest() or extract shared row-to-interaction mapping logic — do not duplicate business rules.
- Reuse ProjectService.findOrCreate() for project create-or-merge by `project_name` in CSV (normalised name match).
- New REST endpoints under **project import** namespace (project identity comes from CSV, not URL path):
  - `GET /api/projects/import/csv-template` — download CSV template (public, no API key)
  - `POST /api/projects/import/csv` — bulk upload; create new projects or merge into existing by `project_name` per row
- Place sample CSV at `src/main/resources/samples/project-performance-import-template.csv`
- Import response SHOULD include per-project summary: project name, whether created or merged, rows imported/failed
- Frontend: add Import page at `/import` with Upload.Dragger — **no required project picker** (project comes from CSV); optional filter/preview of projects in file
- Use TanStack Query mutation for upload; invalidate dashboard/interactions/comparison queries on success.
- CSV columns (minimum): project_name, experiment_name, iteration_name, model, tokens_in, tokens_out, started_at, ended_at. Optional: prompt, project_description, experiment_description, iteration_description, tool_name (repeatable or JSON column).
- ISO-8601 timestamps in CSV (e.g., 2026-06-18T10:00:00Z).
- Comparison page already supports cross-iteration selection within an experiment; extend to allow selecting iterations from different projects/experiments OR document that user creates experiment "imported-run" vs "baseline" within same project for comparison.
- Reference docs/api-contracts-backend.md and CreateInteractionRequest for field alignment.
- No rate limiting on import (consistent with existing spec clarification).
```

### UX Design Requirements

```
UX-DR1: Upload area SHALL use Ant Design Upload.Dragger with clear instructions: accepted format (.csv), max size guidance, and link to download sample file.
UX-DR2: Import page SHALL explain that **project_name in the CSV** determines create vs merge — no project selector required before upload; show help text with link to format doc and template download.
UX-DR3: Import progress SHALL show loading state during upload; disable submit while in flight.
UX-DR4: Results panel SHALL show: rows processed, success count, failure count, expandable list of row errors.
UX-DR5: Empty/error states SHALL use existing EmptyState component patterns where applicable.
UX-DR6: Navigation SHALL include access to Import from Layout or Interactions page (consistent with existing nav: Dashboard, Comparison, Interactions).
UX-DR7: Post-import CTA SHALL guide user to Comparison page to compare imported iterations with platform sample data.
```

### FR Coverage Map

```
FR1:  Epic 1, Story 1.1 — CSV format documentation
FR2:  Epic 1, Story 1.1 — Sample CSV file + download
FR3:  Epic 1, Story 1.3 — Upload UI
FR4:  Epic 1, Story 1.2 — Backend validation with row errors
FR5:  Epic 1, Story 1.2 — Reuse ingest/hierarchy logic
FR6:  Epic 1, Story 1.2 — Import summary response
FR7:  Epic 1, Story 1.4 — Data visible in existing views
FR8:  Epic 1, Story 1.4 — Cross-project comparison support
FR9:  Epic 1, Story 1.3 — Success/failure feedback UI
FR10: Epic 1, Story 1.1 — Sample download accessible from UI
```

## Epic List

### Epic 1: CSV Import & Cross-Project Comparison

Users can upload CSV files containing their LLM performance data, import records into the platform, download a sample template, and compare their imported project metrics against existing platform data (e.g., sample/demo project) using Dashboard, Interactions, and Comparison views.

**FRs covered:** FR1, FR2, FR3, FR4, FR5, FR6, FR7, FR8, FR9, FR10

---

## Epic 1: CSV Import & Cross-Project Comparison

Enable users to bring external LLM performance data into the platform via CSV upload and compare it against data already on the website.

### Story 1.1: CSV Format Specification & Sample Template

As a **platform user**,
I want a documented CSV format and downloadable sample file,
So that I can prepare my data correctly before uploading.

**Acceptance Criteria:**

**Given** I am on the Import page or API docs
**When** I view the format specification
**Then** I see required columns: `project_name`, `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`
**And** I see optional columns: `project_description`, `prompt`, `experiment_description`, `iteration_description`, `tool_name`, `tool_input`, `tool_output`
**And** timestamp format is documented as ISO-8601 (e.g., `2026-06-18T10:00:00Z`)
**And** create-or-merge rules for `project_name` are documented (new project vs merge into existing)

**Given** the sample file exists at `src/main/resources/samples/project-performance-import-template.csv`
**When** I call `GET /api/projects/import/csv-template` (or download from UI)
**Then** I receive a CSV with at least 5 example rows covering multiple models and iterations
**And** the sample includes rows for both a **new** project name and an **existing** project name (for merge demo)
**And** the sample demonstrates one experiment with two iterations suitable for comparison testing

**Given** the sample CSV is downloaded
**When** I open it in Excel or a text editor
**Then** all required columns are present with valid example values
**And** a header row is included

**Given** format documentation is written
**When** a developer reads `docs/csv-import-format.md` (or inline help on Import page)
**Then** field descriptions map 1:1 to `CreateInteractionRequest` backend fields
**And** notes explain that each row's `project_name` drives create-or-merge — not a UI-selected project

---

### Story 1.2: Backend CSV Parse & Bulk Import API (Create or Merge Projects)

As a **platform user** (via UI or API client),
I want to upload a CSV file that creates new projects or merges data into existing projects by name,
So that I can bulk-import my external performance data and compare it with platform data.

**Acceptance Criteria:**

**Given** a valid API key
**When** I POST `multipart/form-data` with field `file` to `/api/projects/import/csv`
**Then** the response is `200 OK` with `SuccessEnvelope<CsvImportResponse>` containing `totalRows`, `successCount`, `failureCount`, `errors[]`, and `projects[]` (per-project: name, created, merged, rowsImported)
**And** each error entry includes `rowNumber`, `field` (optional), and `message`

**Given** a CSV row with `project_name` that does not exist
**When** the import runs
**Then** a new project is created via `ProjectService.findOrCreate()`
**And** interactions are imported under that new project
**And** per-project summary marks `created: true`

**Given** a CSV row with `project_name` matching an existing project (normalised name)
**When** the import runs
**Then** rows merge into the existing project (append experiments/iterations/interactions)
**And** per-project summary marks `created: false` (merged)

**Given** a CSV with rows for multiple different `project_name` values
**When** the import runs
**Then** each project is handled independently (create or merge per name)
**And** summary breaks down results per project

**Given** a CSV row with all required fields valid
**When** the import runs
**Then** an interaction is created via the same business logic as `InteractionService.ingest()`
**And** experiment/iteration are findOrCreated under the row's project
**And** cost estimation and latency derivation match single-ingest behavior

**Given** a CSV row missing required fields (e.g., empty `model`)
**When** the import runs
**Then** that row is skipped (not imported)
**And** a row-level error is included in the response
**And** other valid rows are still imported

**Given** a CSV row with invalid `started_at`/`ended_at` (unparseable or ended before started)
**When** the import runs
**Then** that row fails validation with a clear error message
**And** the response reflects the failure without aborting the entire file

**Given** an empty CSV or CSV with header only
**When** I upload it
**Then** the response returns `failureCount: 0`, `successCount: 0` with an appropriate message
**And** HTTP status is 200 (not 500)

**Given** a non-CSV file or corrupted upload
**When** I POST to the import endpoint
**Then** the response is `400 Bad Request` with `ErrorEnvelope` code `BAD_REQUEST`
**And** no partial data is committed

**Given** an invalid or missing API key
**When** I POST to the import endpoint
**Then** the response is `401 Unauthorized`

**Given** import unit tests
**When** `mvn test` runs
**Then** tests cover: new project creation, merge into existing project, multi-project file, mixed valid/invalid rows, empty file
**And** controller tests use `@WebMvcTest` with SecurityConfig + ApiKeyAuthFilter imported

---

### Story 1.3: Frontend CSV Upload UI

As a **platform user**,
I want an upload button and import page in the web UI,
So that I can import my CSV data without using curl or API tools.

**Acceptance Criteria:**

**Given** I am logged in (API key configured via `VITE_API_KEY`)
**When** I navigate to `/import` from the main navigation
**Then** I see an Import page with file upload area, format help, and "Download CSV Template" link
**And** help text explains that `project_name` in the CSV controls create vs merge (no project picker required)

**Given** I select a valid `.csv` file containing `project_name` column
**When** I click Upload/Import
**Then** a loading indicator appears and the upload POSTs to `/api/projects/import/csv`
**And** on success, a results summary shows total success/failure counts and per-project breakdown (created vs merged)
**And** failed rows are listed in an expandable Ant Design table or list

**Given** import completes successfully with at least one row
**When** the results panel displays
**Then** a button/link "Compare Results" navigates to `/comparison` with helpful hint text
**And** TanStack Query caches for interactions, dashboard, and projects are invalidated/refetched

**Given** the upload fails (network or 4xx/5xx)
**When** the error is returned
**Then** a human-readable error message is shown (no stack trace)
**And** the user can retry without refreshing the page

**Given** I click "Download CSV Template"
**When** the download triggers
**Then** the browser downloads `project-performance-import-template.csv` from `GET /api/projects/import/csv-template`

**Given** frontend tests run
**When** `npm test` executes Import page tests
**Then** tests verify: render upload form, mock successful import shows counts, mock failure shows error message

---

### Story 1.4: Imported Data in Dashboard, Interactions & Cross-Project Comparison

As a **platform user**,
I want my imported data to appear in existing analytics views and compare against other projects,
So that I can evaluate my project's LLM performance relative to platform/sample data.

**Acceptance Criteria:**

**Given** I imported CSV data into project "My LLM Project"
**When** I open the Dashboard and select "My LLM Project" in ProjectSelector
**Then** summary metrics and charts reflect the imported interactions
**And** timeline, tokens-by-model, latency, and tool-usage charts include imported data

**Given** imported data created experiment "csv-import" with iterations "run-a" and "run-b"
**When** I open the Interactions page filtered to "My LLM Project"
**Then** imported interactions appear in the paginated list
**And** clicking an interaction shows full detail in the drawer

**Given** platform has sample data in project "Sample Demo" and my data in "My LLM Project"
**When** I open the Comparison page
**Then** I can select project, experiment, and multiple iterations
**And** I can select iterations from my imported project alongside iterations from the sample project (cross-project comparison)

**Given** cross-project comparison requires UI enhancement
**When** implementing Story 1.4
**Then** Comparison page supports selecting iterations from different projects/experiments in one comparison session OR documents a workflow using two experiments within one project — implementation chooses the minimal change that enables comparing "my data" vs "website sample data"
**And** the comparison table and bar/radar charts render metrics for all selected iterations regardless of source project

**Given** no imported data exists yet
**When** I visit the Import page after loading sample data via admin endpoint
**Then** help text explains I can compare imported project against the sample project using Comparison view

**Given** end-to-end verification
**When** I upload the sample CSV into a new project and navigate to Comparison selecting imported iterations vs sample project iterations
**Then** side-by-side metrics display correctly with no console errors

---

## Validation Summary (Step 4)

| Check | Status |
|-------|--------|
| All FRs (FR1–FR10) covered by stories | ✅ |
| All NFRs addressed in ACs or additional requirements | ✅ |
| UX-DRs (UX-DR1–UX-DR7) covered | ✅ |
| Stories independently completable in order | ✅ |
| No forward dependencies between stories | ✅ |
| User-value epic (not technical layers) | ✅ |
| Single epic — avoids file churn across upload/parse/UI/comparison | ✅ |
| Brownfield patterns respected (SuccessEnvelope, Flyway, Ant Design) | ✅ |
| Ready for `bmad-sprint-planning` → `bmad-create-story` → `bmad-dev-story` | ✅ |
