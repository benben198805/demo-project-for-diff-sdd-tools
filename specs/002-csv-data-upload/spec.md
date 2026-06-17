# Feature Specification: CSV Data Upload for Project Comparison

**Feature Branch**: `002-csv-data-upload`  
**Created**: 2026-06-17  
**Status**: Draft  
**Input**: User description: "add a upload button to upload data for my project and other data, so i can compare my project info with this website. the upload file maybe csv format and provide a sample for me."

## Overview

Users of the LLM Performance Analytics platform need a simple way to bring their own performance data into the system without writing API integrations. This feature adds an upload button to the web interface so users can import interaction records from CSV files — both for their own project and for external or reference datasets — then use the existing dashboard and comparison views to analyze how their project performs relative to other data already on the platform.

## Clarifications

### Session 2026-06-17

- Q: How should users compare data across two different projects? → A: Extend the existing comparison view so users can pick iterations from different projects (and experiments) in one comparison session.
- Q: Where should the CSV upload entry point be placed? → A: Upload button on the dashboard that opens a modal or drawer for file selection, project name, and results.
- Q: How should the project name be resolved when uploading? → A: Row-level `project_name` in CSV takes precedence; the upload modal value is used only as the default for rows that omit `project_name`.
- Q: How should tool-call data be represented in the CSV? → A: JSON array in a single `tools_called` cell (e.g., `[{"tool_name":"search","input_arguments":{...},"output":{...}}]`).
- Q: What should the upload completion summary show when rows are imported into multiple projects? → A: List all distinct project names imported, with per-project row counts (e.g., "My Project: 45 rows, Reference Benchmark: 12 rows").

### User Story 1 - Upload Project Data via CSV (Priority: P1)

A team lead exports LLM interaction metrics from an internal tool as a spreadsheet, converts it to CSV, and uploads it to the platform so their project's performance appears in the dashboard and comparison views alongside data already ingested through other channels.

**Why this priority**: CSV upload is the core capability requested. Without it, users who cannot integrate via API have no way to populate the platform with their own data.

**Independent Test**: Can be fully tested by uploading a valid CSV file assigned to a new project name and verifying that interactions appear in the interactions list, dashboard metrics update, and the project is selectable in navigation.

**Acceptance Scenarios**:

1. **Given** a user is on the dashboard, **When** they click the upload button and select a valid CSV file in the modal, **Then** the system imports all rows, shows a summary (rows imported, rows skipped, project name used), and the new data is immediately available in the dashboard and interactions list.
2. **Given** a CSV file with rows referencing a project, experiment, and iteration that do not yet exist, **When** the user uploads the file, **Then** the system creates the missing hierarchy levels automatically and attaches interactions to them.
3. **Given** a CSV file with one or more invalid rows (missing required fields or invalid values), **When** the user uploads the file, **Then** valid rows are imported, invalid rows are skipped, and the user receives a clear report listing each failed row number and the reason for failure.
4. **Given** a user uploads a CSV for a project name that already has data, **When** the import completes, **Then** new interactions are appended to the existing project without overwriting or deleting prior records.

---

### User Story 2 - Upload External or Reference Data for Comparison (Priority: P2)

A prompt engineer wants to compare their project's metrics against a benchmark dataset (e.g., a competitor's published results or a baseline run from another team). They upload a second CSV file assigned to a separate project (such as "Industry Benchmark" or "Baseline v1") so both datasets coexist on the platform and can be compared side-by-side.

**Why this priority**: The user explicitly wants to compare "my project" with "other data." Supporting a distinct reference dataset is essential to that comparison workflow.

**Independent Test**: Can be fully tested by uploading two CSV files under different project names and verifying that the comparison view can select iterations from both projects (or from experiments within each) and display metrics side-by-side.

**Acceptance Scenarios**:

1. **Given** a user has already uploaded data for "My Project", **When** they upload a second CSV assigned to a different project name (e.g., "Reference Benchmark"), **Then** both projects appear independently in project selection and each retains its own experiments, iterations, and interactions.
2. **Given** two projects with comparable experiment and iteration structures, **When** a user opens the comparison view, **Then** they can select iterations from different projects and experiments within a single comparison session and see normalised metrics displayed side-by-side in the same format used for within-project comparisons.
3. **Given** a user is uploading reference data, **When** they initiate upload, **Then** they can specify or confirm the target project name before import so "other data" is clearly separated from their primary project.

---

### User Story 3 - Download Sample CSV Template (Priority: P3)

A new user wants to understand the expected CSV format before preparing their own export. They download a provided sample CSV file that includes column headers, example rows covering varied models and tool-call patterns, and inline guidance so they can fill in their own data confidently.

**Why this priority**: The user explicitly asked for a sample. A downloadable template reduces upload errors and accelerates onboarding without requiring documentation hunting.

**Independent Test**: Can be fully tested by clicking "Download Sample CSV" and verifying the file contains correct headers, at least 5 example rows, and matches the platform's required interaction fields.

**Acceptance Scenarios**:

1. **Given** a user opens the upload modal from the dashboard, **When** they click "Download Sample CSV", **Then** a CSV file is downloaded containing all required column headers and at least 5 representative example rows spanning at least 2 iterations and 2 models.
2. **Given** a user opens the downloaded sample in a spreadsheet editor, **When** they review the headers, **Then** each column name is self-explanatory and corresponds to a field the platform accepts during import (project, experiment, iteration, model, tokens, timestamps, etc.).
3. **Given** a user fills in the sample template with their own data and uploads it, **When** the import runs, **Then** the file is accepted without format errors (assuming valid values).

---

### User Story 4 - Review Upload Progress and Results (Priority: P4)

After selecting a file, the user sees clear feedback during and after upload — including progress indication for large files, a success summary, and actionable error details — so they know exactly what was imported and what needs correction.

**Why this priority**: Transparent feedback prevents confusion when partial imports occur and aligns with the platform's UX consistency principles.

**Independent Test**: Can be fully tested by uploading a mixed valid/invalid CSV and verifying the result panel shows counts and per-row error messages without requiring navigation away from the upload flow.

**Acceptance Scenarios**:

1. **Given** a user selects a CSV file larger than 100 rows, **When** the upload is in progress, **Then** the user sees a loading or progress indicator and cannot trigger a duplicate upload until the current one completes.
2. **Given** an upload completes successfully with no errors, **When** the result is shown, **Then** the user sees the number of interactions imported, a per-project breakdown of row counts, and a link or button to view the imported data in the dashboard or interactions list.
3. **Given** an upload completes with some skipped rows, **When** the result is shown, **Then** the user sees a downloadable or copyable error report listing row numbers and human-readable failure reasons.
4. **Given** a user selects a non-CSV file (e.g., .xlsx or .json), **When** they attempt upload, **Then** the system rejects the file immediately with a message stating only CSV files are accepted.

---

### Edge Cases

- What happens when the CSV has duplicate header names or missing required headers?
- What happens when timestamp values use different formats (ISO 8601 vs. locale-specific date strings)?
- How does the system handle a CSV with thousands of rows — is there a row limit, and is feedback still timely?
- What happens when numeric fields contain non-numeric text (e.g., "N/A" for tokens)?
- What happens when `ended_at` is before `started_at` in a CSV row?
- What happens when the same CSV is uploaded twice — are duplicate interactions created?
- What happens when a CSV row exceeds field length limits (e.g., very long project or model names)?
- How does the system handle empty CSV files or files with headers only?
- What happens when the CSV uses a character encoding other than UTF-8?
- What happens when a row omits `project_name` and no default project name is provided in the upload modal?
- What happens when the `tools_called` cell contains malformed JSON?
- What happens when tool-call information is omitted entirely from a row?

## Requirements *(mandatory)*

### Functional Requirements

**Upload Interface**

- **FR-001**: System MUST provide a clearly visible upload button on the dashboard that opens a modal or drawer for CSV file selection, optional project name entry, upload progress, and results summary. The file-selection control MUST be restricted to CSV files.
- **FR-002**: System MUST allow the user to specify a default project name in the upload modal. Row-level `project_name` values in the CSV take precedence; the modal value applies only to rows that omit `project_name`, enabling distinct projects for "my project" and reference data within the same or separate uploads.
- **FR-003**: System MUST display upload progress and a completion summary showing: total rows processed, rows successfully imported, rows skipped, and a per-project breakdown listing each distinct project name imported with its row count (e.g., "My Project: 45 rows, Reference Benchmark: 12 rows").

**CSV Format and Validation**

- **FR-004**: System MUST accept CSV files with a header row defining column names. Required columns MUST include: `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`. The `project_name` column is optional; when absent on a row, the default project name from the upload modal is used.
- **FR-005**: System MUST support optional columns including: `project_description`, `experiment_description`, `iteration_description`, `prompt`, and `tools_called`. When present, `tools_called` MUST be a JSON array in a single cell, where each element contains `tool_name`, `input_arguments`, and `output` fields matching the platform's tool-call model.
- **FR-006**: System MUST validate each row before import and reject individual rows that fail validation while continuing to import valid rows in the same file.
- **FR-007**: System MUST return human-readable, row-level error messages for validation failures (missing required fields, missing project name when neither row-level `project_name` nor modal default is provided, invalid timestamps, negative token counts, ended_at before started_at, unparseable values).
- **FR-008**: System MUST reject files that are not CSV format or that lack required header columns, with a clear error before row processing begins.

**Data Import Behaviour**

- **FR-009**: System MUST import each valid CSV row as an interaction record using the same data model and hierarchy (Project → Experiment → Iteration → Interaction) as records ingested through other platform channels.
- **FR-010**: System MUST automatically create project, experiment, and iteration entities when a CSV row references names that do not yet exist, consistent with existing ingest behaviour.
- **FR-011**: System MUST append imported interactions to existing projects when the project name matches; imported data MUST NOT overwrite or delete existing records.
- **FR-012**: System MUST calculate derived metrics (latency, total tokens, tokens per second, estimated cost) for each imported row using the same rules applied to other ingestion paths.

**Sample Template**

- **FR-013**: System MUST provide a downloadable sample CSV file accessible from the dashboard upload modal without requiring the user to upload anything first.
- **FR-014**: The sample CSV MUST include all required and optional column headers, at least 5 example rows, data spanning at least 2 iterations and 2 model identifiers, and at least one row demonstrating optional fields (prompt and/or tools_called).
- **FR-015**: The sample CSV MUST use column names and value formats that match what the import process expects so users can modify the sample directly and upload it successfully.

**Comparison Integration**

- **FR-016**: Data imported via CSV MUST appear in the dashboard, interactions list, and iteration comparison view with no distinction from data ingested through other channels.
- **FR-017**: The comparison view MUST be extended to allow selecting iterations from different projects and experiments in a single session, so users can compare their primary project against a separately uploaded reference project side-by-side.
- **FR-018**: After a successful upload, the system MUST offer a direct path (link or button) to view the imported project's dashboard or open the comparison view pre-filtered to that project.

**Error Reporting**

- **FR-019**: System MUST provide an error report after import when one or more rows fail, listing row number (1-based, excluding header), field name when applicable, and a plain-language reason.
- **FR-020**: Users MUST be able to review the error report without losing context of the upload flow (inline display or downloadable file).

### Key Entities

- **Upload Job**: A single user-initiated CSV import attempt. Tracks file name, target project, row counts (total, imported, skipped), status (in progress, completed, failed), and timestamp.
- **Import Error**: A record of one rejected CSV row. Contains row number, field name (if applicable), raw value (if safe to display), and human-readable reason.
- **CSV Template**: A pre-built sample file provided by the platform demonstrating the expected column layout and example interaction data. Not stored as platform data until uploaded by a user.
- **Project / Experiment / Iteration / Interaction**: Existing platform entities; CSV import populates the same hierarchy and fields as other ingestion methods.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Users can upload a valid CSV file of up to 1,000 rows and see imported data reflected in the dashboard within 30 seconds of confirming upload.
- **SC-002**: At least 90% of users who download the sample CSV and modify only the example values can successfully upload on their first attempt without format errors.
- **SC-003**: Users can compare their primary project against a separately uploaded reference project in the comparison view within 2 minutes of completing both uploads, without manual data transformation.
- **SC-004**: When a CSV contains invalid rows, 100% of failed rows appear in the error report with an actionable reason and correct row number.
- **SC-005**: Upload completion summary (imported count, skipped count, per-project row breakdown) is visible to the user within 5 seconds of the import finishing for files up to 1,000 rows.
- **SC-006**: Non-CSV file selection attempts are blocked immediately with a clear message, with zero server-side processing of rejected file types.

## Assumptions

- CSV files use comma (`,`) as the delimiter and UTF-8 encoding. Other delimiters and encodings are out of scope for the initial version.
- The `tools_called` optional column, when present, MUST be a JSON array in a single cell (e.g., `[{"tool_name":"search","input_arguments":{},"output":{}}]`). The sample CSV MUST include a documented example. Rows omitting `tools_called` import with zero tool calls. Multi-row tool expansion within CSV is out of scope.
- Prompt text in CSV is stored with the same retention and compression behaviour as data ingested through other channels.
- Upload appends data by default; bulk replace or "clear project before import" is out of scope unless added in a future iteration.
- Maximum file size for the initial version is 10 MB or 5,000 rows, whichever limit is reached first; larger bulk imports should use the existing programmatic ingestion channel.
- Project name resolution: row-level `project_name` in the CSV takes precedence. The upload modal provides a default project name applied only to rows that omit `project_name`. At least one of (modal default, row-level `project_name`) MUST be present for each row to import successfully.
- "Other data" is represented as a separate project with its own name, not a special entity type. Cross-project comparison is done by extending the existing comparison view to support iteration selection across projects and experiments in one session.
- Timestamp columns accept ISO 8601 format (e.g., `2026-06-17T10:30:00Z`); other formats may be rejected with a clear error.
- Duplicate uploads of the same file create duplicate interaction records; deduplication is out of scope for this iteration.

## Out of Scope

- Excel (.xlsx), JSON, or Parquet file upload formats.
- Real-time or streaming CSV ingestion.
- Scheduled or automated recurring CSV imports.
- CSV export of existing platform data (upload/import only in this feature).
- Multi-user permissions or access control over who can upload to which project.
- Automatic deduplication of identical CSV rows across uploads.
- API endpoint for CSV upload (web UI upload only in this iteration; programmatic bulk ingest remains via existing interaction creation channels).
