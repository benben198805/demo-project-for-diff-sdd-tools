# Peer Project Import

## Purpose

Allow users to import peer project interaction data via CSV for cross-project comparison on the LLM Analytics platform.

## Requirements

### Requirement: Peer project CSV import endpoint

The system SHALL expose `POST /api/peer-projects/import` accepting `multipart/form-data` with a single `file` field containing a UTF-8 CSV. Each valid row SHALL be persisted as an interaction via the existing ingest pipeline, creating or merging Project, Experiment, and Iteration hierarchy by name.

#### Scenario: Successful import of valid CSV

- **WHEN** a client posts a valid CSV with 3 rows to `POST /api/peer-projects/import`
- **THEN** the system returns HTTP 200 with a summary including `rowsImported: 3`, `rowsFailed: 0`, and `projectsAffected` listing the project names from the file

#### Scenario: Partial import with row errors

- **WHEN** a CSV contains 5 rows and row 3 has `ended_at` before `started_at`
- **THEN** the system imports the 4 valid rows, returns HTTP 200 with `rowsImported: 4`, `rowsFailed: 1`, and an `errors` array identifying row 3 and the validation message

#### Scenario: Missing required column

- **WHEN** a CSV is missing the `model` column header
- **THEN** the system returns HTTP 422 with a clear message listing the missing required columns

#### Scenario: Empty file

- **WHEN** a client posts an empty CSV (headers only or no rows)
- **THEN** the system returns HTTP 422 indicating no data rows to import

#### Scenario: Unauthenticated request

- **WHEN** a request lacks a valid `X-API-Key` header
- **THEN** the system returns HTTP 401

#### Scenario: File exceeds row limit

- **WHEN** a CSV contains more than 1000 data rows (excluding header)
- **THEN** the system returns HTTP 413 with a message stating the v1 limit of 1000 rows

### Requirement: Home project merge on matching project_name

When `homeProjectId` is provided on import, rows whose `project_name` normalises to the home project's name SHALL be ingested into that home project. The system MUST NOT reject import solely because `project_name` matches the home project. Rows with a different `project_name` SHALL create or merge peer projects via standard ingest behaviour. The import response SHALL include `homeProjectRowsImported` counting rows merged into the home project.

#### Scenario: Rows augment home project

- **WHEN** a client posts a CSV with `homeProjectId` set to project "My Bot" and 2 rows have `project_name` "My Bot" and 3 rows have `project_name` "Other Bot"
- **THEN** the system imports all 5 rows, returns `homeProjectRowsImported: 2`, and lists both project names in `projectsAffected`

#### Scenario: All rows target home project

- **WHEN** every row's `project_name` matches the home project name
- **THEN** the system imports all rows into the home project and returns `homeProjectRowsImported` equal to `rowsImported`

### Requirement: CSV column schema for peer project import

The import SHALL require columns: `project_name`, `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`. The import SHALL accept optional columns: `project_description`, `experiment_description`, `iteration_description`, `prompt`, `tools_called`. Date values MUST be ISO-8601 offset datetimes. `tokens_in` and `tokens_out` MUST be non-negative integers.

#### Scenario: Row with optional prompt

- **WHEN** a row includes all required columns plus `prompt`
- **THEN** the stored interaction includes the gzip-compressed prompt text

#### Scenario: Row with tools_called JSON

- **WHEN** a row includes `tools_called` as a valid JSON array of tool call objects
- **THEN** the stored interaction includes the corresponding tool call records

#### Scenario: Invalid date format

- **WHEN** a row has `started_at` value `06/01/2026 10:00`
- **THEN** that row fails validation with a message indicating ISO-8601 format is required

### Requirement: Import template download

The system SHALL expose `GET /api/peer-projects/import-template` returning a CSV file with header row and at least two example data rows demonstrating required columns and ISO-8601 dates. The response SHALL use `Content-Type: text/csv` and `Content-Disposition: attachment` with filename `peer-project-import-template.csv`.

#### Scenario: Download template

- **WHEN** a client sends `GET /api/peer-projects/import-template`
- **THEN** the system returns HTTP 200 with a CSV attachment containing all required column headers and example rows

### Requirement: Web UI peer project upload

The Comparison page SHALL provide an "Import peer project" control that allows the user to select a CSV file, submit it to `POST /api/peer-projects/import`, and display the import result summary. The page SHALL provide a link or button to download the import template from `GET /api/peer-projects/import-template`.

#### Scenario: User imports peer project CSV

- **WHEN** a user selects a valid CSV and confirms import on the Comparison page
- **THEN** the UI shows a success notification with imported row count and refreshes available projects/iterations for selection

#### Scenario: User downloads template before import

- **WHEN** a user clicks "Download import template" on the Comparison page
- **THEN** the browser downloads `peer-project-import-template.csv`

#### Scenario: Import fails validation

- **WHEN** the server returns validation errors for an import
- **THEN** the UI displays the error summary including failed row numbers and messages
