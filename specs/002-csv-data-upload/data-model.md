# Data Model: CSV Data Upload for Project Comparison

**Phase**: 1 — Design  
**Date**: 2026-06-17  
**Feature**: `002-csv-data-upload`

---

## Entity Overview

This feature introduces **no new database tables**. CSV import populates the existing hierarchy from `001-llm-perf-analytics`:

```text
Project (1) ──< (n) Experiment (1) ──< (n) Iteration (1) ──< (n) Interaction (1) ──< (n) ToolCall
```

Ephemeral DTOs model the upload request/response lifecycle in memory only.

---

## Persistent Entities (unchanged schema)

CSV rows map 1:1 to existing ingest payloads. See `specs/001-llm-perf-analytics/data-model.md` for full field definitions on `Project`, `Experiment`, `Iteration`, `Interaction`, and `ToolCall`.

### CSV Column → Entity Mapping

| CSV Column | Target | Required | Notes |
|------------|--------|----------|-------|
| `project_name` | `Project.name` | Conditional | Required per row unless modal `defaultProjectName` provided |
| `project_description` | `Project.description` | No | Passed to `findOrCreate` |
| `experiment_name` | `Experiment.name` | Yes | |
| `experiment_description` | `Experiment.description` | No | |
| `iteration_name` | `Iteration.name` | Yes | |
| `iteration_description` | `Iteration.description` | No | |
| `model` | `Interaction.model` | Yes | Max 100 chars |
| `prompt` | `Interaction.prompt_compressed` | No | Gzip-compressed on ingest |
| `tokens_in` | `Interaction.tokens_in` | Yes | Integer ≥ 0 |
| `tokens_out` | `Interaction.tokens_out` | Yes | Integer ≥ 0 |
| `started_at` | `Interaction.started_at` | Yes | ISO 8601 → `OffsetDateTime` |
| `ended_at` | `Interaction.ended_at` | Yes | ISO 8601; must be ≥ `started_at` |
| `tools_called` | `ToolCall[]` | No | JSON array in single cell |

**Derived on ingest** (not in CSV): `latency_ms`, `total_tokens`, `tokens_per_second`, `estimated_cost`.

---

## Ephemeral DTOs (API layer)

### CsvImportRequest (multipart form)

| Field | Type | Required | Notes |
|-------|------|----------|-------|
| `file` | MultipartFile | Yes | `.csv`, max 10 MB |
| `defaultProjectName` | String | No | Applied when row omits `project_name` |

### CsvImportResponse

| Field | Type | Notes |
|-------|------|-------|
| `fileName` | String | Original uploaded file name |
| `totalRows` | Integer | Data rows attempted (excludes header) |
| `importedRows` | Integer | Successfully ingested |
| `skippedRows` | Integer | Failed validation or ingest |
| `projectCounts` | Map<String, Integer> | Project name → imported row count |
| `errors` | List<CsvImportError> | Empty if no failures |
| `importedInteractionIds` | List<UUID> | Optional; useful for tests/debug |

### CsvImportError

| Field | Type | Notes |
|-------|------|-------|
| `rowNumber` | Integer | 1-based data row index (header = row 0) |
| `field` | String | Nullable; e.g., `tokens_in`, `tools_called` |
| `message` | String | Human-readable reason |
| `rawValue` | String | Optional; omitted if prompt or large payload |

### IterationOptionResponse (comparison picker)

| Field | Type | Notes |
|-------|------|-------|
| `iterationId` | UUID | |
| `projectName` | String | |
| `experimentName` | String | |
| `iterationName` | String | |
| `label` | String | `"{projectName} / {experimentName} / {iterationName}"` |

---

## Validation Rules

### File-level (reject entire upload)

| Rule | Error |
|------|-------|
| File extension ≠ `.csv` | Immediate client + server rejection |
| Missing required header column | `400` with list of missing columns |
| Duplicate header names | `400` with duplicate names |
| Zero data rows | `400` "CSV contains no data rows" |
| > 5,000 data rows | `400` with row limit message |
| File size > 10 MB | `400` with size limit message |

**Required headers**: `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`.

### Row-level (skip row, continue import)

| Rule | Error message pattern |
|------|----------------------|
| Missing effective project name | "Project name is required" |
| Blank required field | "{field} is required" |
| Non-integer tokens | "{field} must be a non-negative integer" |
| Negative tokens | "{field} must be ≥ 0" |
| Unparseable timestamp | "{field} must be ISO 8601 format" |
| `ended_at` < `started_at` | "ended_at must be on or after started_at" |
| Malformed `tools_called` JSON | "tools_called must be a valid JSON array" |
| Field length exceeded | "{field} exceeds maximum length" |
| Ingest exception from service | Propagate service message |

---

## State Transitions

### Upload Job (logical, in-memory)

```text
[User selects file] → VALIDATING_FILE → PROCESSING_ROWS → COMPLETED
                              ↓                    ↓
                         FAILED (file)      COMPLETED (partial — some row errors)
```

No persisted state between requests. Re-uploading the same file creates duplicate interactions (per spec assumption).

---

## Sample CSV Schema

File: `interaction-import-sample.csv`

```csv
project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at,prompt,tools_called
My Project,Support Bot Eval,gpt-4o-baseline,gpt-4o,1200,350,2026-06-17T10:00:00Z,2026-06-17T10:00:04Z,"Summarize the ticket",""
Reference Benchmark,Support Bot Eval,gpt-4o-baseline,gpt-4o,1100,320,2026-06-17T11:00:00Z,2026-06-17T11:00:03Z,"Summarize the ticket",""
My Project,Support Bot Eval,claude-sonnet-v2,claude-3-5-sonnet-20241022,980,280,2026-06-17T10:05:00Z,2026-06-17T10:05:05Z,"Summarize the ticket",""
My Project,Tool Use Eval,with-search,gpt-4o,450,120,2026-06-17T10:10:00Z,2026-06-17T10:10:06Z,"Find policy docs","[{""tool_name"":""search"",""input_arguments"":{""query"":""refund policy""},""output"":{""hits"":3}}]"
Reference Benchmark,Tool Use Eval,with-search,gpt-4o,420,110,2026-06-17T11:10:00Z,2026-06-17T11:10:05Z,"Find policy docs","[{""tool_name"":""search"",""input_arguments"":{""query"":""refund policy""},""output"":{""hits"":2}}]"
```

Minimum 5 rows, ≥ 2 iterations, ≥ 2 models, ≥ 1 row with `tools_called` JSON (FR-014).
