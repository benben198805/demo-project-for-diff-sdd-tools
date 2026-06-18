# CSV Import Format

This document defines the CSV format for bulk-importing LLM performance data via `POST /api/projects/import/csv` (Story 1.2). Download the template from `GET /api/projects/import/csv-template` (no API key required).

## Overview

Each CSV row represents one LLM interaction. Rows include a **`project_name`** that drives **create-or-merge** behavior:

| Scenario | Behavior |
|----------|----------|
| **New project** — `project_name` not in the database | Create the project, then import experiments, iterations, and interactions |
| **Existing project** — `project_name` matches by normalised name | Merge rows into that project (append experiments/iterations/interactions) |

A single CSV file may contain rows for **multiple projects** (new and existing mixed).

Import reuses the same hierarchy logic as single-row ingest (`InteractionService.ingest()` → `ProjectService.findOrCreate` → `ExperimentService.findOrCreate` → `IterationService.findOrCreate`).

### Existing platform projects (sample data)

After loading sample data via `POST /api/admin/sample-data`, these project names exist and can be used for **merge** demos in your CSV:

- `Customer Support Bot`
- `Code Review Assistant`
- `Document Summarizer`

The downloadable template includes rows for `my-external-project` (new) and `Document Summarizer` (existing).

## Required columns

| Column | Type | Maps to | Notes |
|--------|------|---------|-------|
| `project_name` | string | `CreateInteractionRequest.projectName` | Max 255 chars; create or merge by normalised name |
| `experiment_name` | string | `CreateInteractionRequest.experimentName` | Max 255 chars |
| `iteration_name` | string | `CreateInteractionRequest.iterationName` | Max 255 chars |
| `model` | string | `CreateInteractionRequest.model` | Max 100 chars; e.g. `gpt-4o`, `claude-3-5-sonnet` |
| `tokens_in` | integer | `CreateInteractionRequest.tokensIn` | ≥ 0 |
| `tokens_out` | integer | `CreateInteractionRequest.tokensOut` | ≥ 0 |
| `started_at` | ISO-8601 datetime | `CreateInteractionRequest.startedAt` | e.g. `2026-06-18T10:00:00Z` |
| `ended_at` | ISO-8601 datetime | `CreateInteractionRequest.endedAt` | Must be ≥ `started_at` |

## Optional columns

| Column | Type | Maps to | Notes |
|--------|------|---------|-------|
| `project_description` | string | `CreateInteractionRequest.projectDescription` | Used when **creating** a new project only |
| `experiment_description` | string | `CreateInteractionRequest.experimentDescription` | |
| `iteration_description` | string | `CreateInteractionRequest.iterationDescription` | |
| `prompt` | string | `CreateInteractionRequest.prompt` | Stored gzip-compressed on ingest |
| `tool_name` | string | `ToolCallRequest.toolName` | If present, creates one tool call for the interaction |
| `tool_input` | JSON string | `ToolCallRequest.inputArguments` | Object JSON, e.g. `{"query":"Q1 sales"}` |
| `tool_output` | JSON string | `ToolCallRequest.output` | Object JSON, e.g. `{"results":3}` |

## Timestamp format

Use ISO-8601 with timezone offset or `Z` for UTC:

```
2026-06-18T10:00:00Z
2026-06-18T10:00:00+08:00
```

## Tool columns

When `tool_name` is provided, the importer creates a single tool call on that interaction:

- `tool_input` and `tool_output` must be valid JSON **object** strings (double-quote CSV escaping applies in Excel/editors).
- If `tool_name` is empty, tool columns are ignored.

Example row with tool call:

```csv
my-project,exp-1,run-1,gpt-4o,500,200,2026-06-01T10:00:00Z,2026-06-01T10:00:02Z,"Query data",search,"{""query"":""sales""}","{""count"":5}"
```

## Multi-project example

```csv
project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
brand-new-project,demo-exp,baseline,gpt-4o,100,50,2026-06-01T10:00:00Z,2026-06-01T10:00:01Z
Document Summarizer,demo-exp,baseline,gpt-4o,200,80,2026-06-01T11:00:00Z,2026-06-01T11:00:02Z
```

Row 1 creates `brand-new-project`. Row 2 merges into the existing `Document Summarizer` project.

## Template file

- **Classpath:** `src/main/resources/samples/project-performance-import-template.csv`
- **Download:** `GET /api/projects/import/csv-template`
- **Filename:** `project-performance-import-template.csv`

The template includes 6 example rows: a new project (`my-external-project`) with two iterations (`baseline-run`, `optimized-run`), plus merge rows targeting `Document Summarizer`.

## API endpoints

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| `GET` | `/api/projects/import/csv-template` | None | Download this template |
| `POST` | `/api/projects/import/csv` | `X-API-Key` | Upload CSV (Story 1.2) |

## Related documentation

- [API Contracts — Backend](./api-contracts-backend.md)
- [Data Models — Backend](./data-models-backend.md)
