# Quickstart: CSV Data Upload for Project Comparison

**Feature**: `002-csv-data-upload`  
**Stack**: Spring Boot 3.3 (Java 21) · React 18 (Vite) · PostgreSQL 16 · Docker Compose  
**Prerequisites**: See [001 quickstart](../001-llm-perf-analytics/quickstart.md) for environment setup.

---

## 1. Start the Application

```bash
docker compose up --build
```

Open http://localhost:8080

---

## 2. Download the Sample CSV

### Via UI (after implementation)

1. Open the **Dashboard**.
2. Click **Upload CSV**.
3. Click **Download Sample CSV**.
4. Save `llm-interaction-import-sample.csv`.

### Via API (available once implemented)

```bash
curl -s -H "X-API-Key: dev-key-change-in-production" \
  http://localhost:8080/api/llm-perf-analytics/interaction-csv/sample \
  -o sample.csv
head -3 sample.csv
```

**Expected**: Header row with `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`, plus optional columns. At least 5 data rows.

---

## 3. Upload Your Project Data

### Via UI

1. On the Dashboard, click **Upload CSV**.
2. Enter default project name: `My Project` (optional if CSV has `project_name` column).
3. Select your CSV file.
4. Confirm upload and wait for the summary.

**Expected summary**:
- Total rows processed, imported, skipped
- Per-project breakdown (e.g., `My Project: 5 rows`)
- Link to view dashboard or open comparison

### Via API

```bash
curl -X POST http://localhost:8080/api/llm-perf-analytics/interaction-csv/upload \
  -H "X-API-Key: dev-key-change-in-production" \
  -F "file=@sample.csv" \
  -F "defaultProjectName=My Project"
```

**Expected response** (`200`):

```json
{
  "data": {
    "fileName": "sample.csv",
    "totalRows": 5,
    "importedRows": 5,
    "skippedRows": 0,
    "projectCounts": { "My Project": 3, "Reference Benchmark": 2 },
    "errors": []
  },
  "timestamp": "..."
}
```

---

## 4. Upload Reference / Benchmark Data

Upload a second CSV (or a file with `project_name` column set to `Reference Benchmark`) so both datasets coexist:

```bash
curl -X POST http://localhost:8080/api/llm-perf-analytics/interaction-csv/upload \
  -H "X-API-Key: dev-key-change-in-production" \
  -F "file=@benchmark.csv" \
  -F "defaultProjectName=Reference Benchmark"
```

**Expected**: Dashboard and interactions list show data for both projects. No overwrite of existing `My Project` records.

---

## 5. Compare Across Projects

### Via UI

1. Navigate to **Comparison**.
2. In the iteration multi-select, search and pick iterations from **different projects** (labels show `Project / Experiment / Iteration`).
3. Select at least 2 iterations.
4. Verify side-by-side metrics table and charts render.

### Via API

```bash
# List picker options
curl -s -H "X-API-Key: dev-key-change-in-production" \
  http://localhost:8080/api/llm-perf-analytics/comparison/iteration-catalog | jq '.data[:3]'

# Compare two iteration IDs (from different projects)
curl -s -H "X-API-Key: dev-key-change-in-production" \
  "http://localhost:8080/api/comparison?iterationIds=<UUID1>&iterationIds=<UUID2>" | jq .
```

**Expected**: `200` with ≥ 2 `IterationMetrics` objects; table shows avg latency, tokens, tool call rate, cost.

---

## 6. Validate Error Handling

### Invalid file type

Upload a `.json` or `.xlsx` file via the modal.

**Expected**: Immediate client-side rejection; no server request.

### Missing required header

Create `bad.csv` with only `model,tokens_in` columns and upload.

**Expected**: `400` with message listing missing required columns; zero rows imported.

### Partial row failure

Add a row with `tokens_in=not-a-number` to an otherwise valid CSV.

**Expected**: `200` with `skippedRows: 1`, valid rows imported, `errors` array containing row number and field reason.

### Missing project name

Upload a CSV without `project_name` column and without setting modal default.

**Expected**: Each row skipped with `"Project name is required"` (or file rejected if no default and no column — per row validation).

---

## 7. Run Tests

```bash
# Backend
mvn test -Dtest=CsvImportServiceTest,CsvImportControllerTest,CsvImportIntegrationTest

# Frontend
cd frontend && npm test -- --run CsvUploadModal Comparison
```

**Expected**: All tests pass; coverage gate ≥ 80% maintained.

---

## 8. Performance Smoke Check

Upload a CSV with 1,000 valid rows (generate with a script or split sample).

**Expected** (per SC-001 / SC-005):
- Import completes within 30 seconds
- Summary visible within 5 seconds of completion
- Dashboard reflects new interactions without page reload (after cache invalidation)

---

## Validation Checklist

| Scenario | Pass criteria |
|----------|---------------|
| Sample CSV download | Correct headers + ≥ 5 rows |
| Single-project upload | Interactions appear in list/dashboard |
| Multi-project CSV | Per-project counts in summary |
| Cross-project comparison | 2+ iterations from different projects compared |
| Partial import | Valid rows saved; errors listed by row |
| Append behavior | Re-upload adds rows; no deletion |
| Non-CSV rejected | Client blocks before upload |

See [data-model.md](data-model.md) for column mapping and [contracts/openapi.yaml](contracts/openapi.yaml) for API shapes.
