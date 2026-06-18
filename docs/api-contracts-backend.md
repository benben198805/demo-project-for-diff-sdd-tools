# API Contracts — Backend

**Base URL:** `/api`  
**Authentication:** `X-API-Key` header required on all `/api/**` endpoints except `GET /api/projects/import/csv-template` (public template download)  
**Response envelope:** `{ "data": <T>, "timestamp": "<ISO-8601>" }`  
**Error envelope:** `{ "message": "...", "errors": [...], "timestamp": "..." }`

Default API key (dev): `dev-key-change-in-production` (configurable via `app.security.api-key` / `APP_API_KEY`)

---

## Projects

### `GET /api/projects`

List projects (paginated).

| Param | Type | Default | Description |
|-------|------|---------|-------------|
| `page` | int | 0 | Page index |
| `size` | int | 20 | Page size |

**Response:** `Page<ProjectResponse>` — `{ id, name, description, createdAt }`

### `POST /api/projects`

Create a project.

**Body:** `{ "name": string, "description"?: string }`  
**Response:** `201` — `ProjectResponse`

### `GET /api/projects/{id}`

Get project by UUID.

### `DELETE /api/projects/{id}`

Delete project (cascades to experiments, iterations, interactions).  
**Response:** `204 No Content`

---

## Project Import (CSV)

Bulk-import LLM performance data with **create-or-merge by `project_name`**. See [CSV Import Format](./csv-import-format.md) for column spec.

### `GET /api/projects/import/csv-template`

Download the CSV import template. **No API key required.**

**Response:** `200` — raw CSV file  
**Headers:** `Content-Type: text/csv`, `Content-Disposition: attachment; filename="project-performance-import-template.csv"`

### `POST /api/projects/import/csv`

Upload a CSV file. Creates new projects or merges into existing projects by normalised `project_name` per row. A single file may contain rows for multiple projects.

**Content-Type:** `multipart/form-data`  
**Field:** `file` — CSV file (`.csv`)

**Response:** `200` — `SuccessEnvelope<CsvImportResponse>`

```json
{
  "data": {
    "totalRows": 3,
    "successCount": 2,
    "failureCount": 1,
    "message": null,
    "errors": [
      { "rowNumber": 4, "field": "model", "message": "model is required" }
    ],
    "projects": [
      { "projectName": "my-external-project", "created": true, "rowsImported": 1, "rowsFailed": 1 },
      { "projectName": "Document Summarizer", "created": false, "rowsImported": 1, "rowsFailed": 0 }
    ]
  }
}
```

| Field | Description |
|-------|-------------|
| `totalRows` | Data rows processed (success + failure) |
| `successCount` | Rows imported |
| `failureCount` | Rows skipped due to validation/parse errors |
| `message` | Info message (e.g. header-only file) |
| `errors[]` | Row-level errors: `rowNumber`, `field`, `message` |
| `projects[]` | Per-project summary: `projectName`, `created` (true = new project), `rowsImported`, `rowsFailed` |

**Errors:** `400 BAD_REQUEST` — invalid/missing file, wrong extension, missing CSV columns  
**Errors:** `401 UNAUTHORIZED` — missing/invalid API key

---

## Experiments

### `GET /api/projects/{projectId}/experiments`

List experiments for a project.

**Response:** `List<ExperimentResponse>` — `{ id, projectId, name, description, createdAt }`

### `DELETE /api/experiments/{id}`

Delete experiment (cascades). **Response:** `204`

---

## Iterations

### `GET /api/experiments/{experimentId}/iterations`

List iterations for an experiment.

**Response:** `List<IterationResponse>` — `{ id, experimentId, name, description, createdAt }`

---

## Interactions

### `POST /api/interactions`

Ingest a new interaction. Auto-creates project/experiment/iteration if named in request.

**Body:** `CreateInteractionRequest`
```json
{
  "projectName": "string",
  "experimentName": "string",
  "iterationName": "string",
  "model": "string",
  "prompt": "string",
  "responseMetadata": "string (JSON)",
  "tokensIn": 0,
  "tokensOut": 0,
  "startedAt": "ISO-8601",
  "endedAt": "ISO-8601",
  "toolCalls": [
    { "toolName": "string", "inputArguments": {}, "output": {}, "sequenceOrder": 0, "calledAt": "ISO-8601" }
  ]
}
```

**Response:** `201` — `InteractionDetailResponse`

### `GET /api/interactions`

List interactions with filters (paginated).

| Param | Type | Description |
|-------|------|-------------|
| `model` | string | Filter by model name |
| `projectId` | UUID | Filter by project |
| `experimentId` | UUID | Filter by experiment |
| `iterationId` | UUID | Filter by iteration |
| `from` / `to` | ISO-8601 | Date range on `startedAt` |
| `minLatencyMs` / `maxLatencyMs` | long | Latency range |
| `page` | int | Default 0 |
| `size` | int | Default 20 |
| `sort` | string | Sort field |

**Response:** `Page<InteractionSummaryResponse>`

### `GET /api/interactions/{id}`

Get interaction detail including tool calls and decompressed prompt.

### `DELETE /api/interactions/{id}`

Delete interaction. **Response:** `204`

---

## Dashboard

All endpoints accept optional `projectId`, `from`, `to` query params.

| Method | Path | Response |
|--------|------|----------|
| GET | `/api/dashboard/summary` | `DashboardSummaryResponse` — totals, averages, cost |
| GET | `/api/dashboard/timeline` | `List<TimelineDataPoint>` — `granularity` param (default `day`) |
| GET | `/api/dashboard/tokens-by-model` | `List<TokensByModelEntry>` |
| GET | `/api/dashboard/latency-distribution` | `List<LatencyBucketEntry>` — `buckets` param (default 10) |
| GET | `/api/dashboard/tool-usage` | `List<ToolUsageEntry>` — `limit` param (default 20) |

---

## Comparison

### `GET /api/comparison`

Compare metrics across iterations. **Cross-project:** pass iteration IDs from any projects/experiments in one request.

| Param | Type | Required |
|-------|------|----------|
| `iterationIds` | `List<UUID>` | Yes (repeatable query param) |

**Response:** `List<IterationMetrics>` — per-iteration aggregates

---

## Admin

### `POST /api/admin/sample-data`

Load sample project/experiment/iteration/interaction data.

**Response:** `SampleDataResponse` — `{ message, projectsCreated, interactionsCreated }`

---

## Actuator (no API key)

| Path | Description |
|------|-------------|
| `/actuator/health` | Health check |
| `/actuator/info` | App info |
| `/actuator/metrics` | Metrics |

---

## SPA Fallback (no API key)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/` | Serves `index.html` |
| GET | `/{path}/**` | Forwards non-API routes to `index.html` |

---

## OpenAPI Reference

Full OpenAPI spec: [`specs/001-llm-perf-analytics/contracts/openapi.yaml`](../specs/001-llm-perf-analytics/contracts/openapi.yaml)

---

_Documentation generated by BMAD Method `document-project` workflow_
