# Story 1.1: CSV Format Specification & Sample Template

Status: ready-for-dev

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a **platform user**,
I want a documented CSV format and downloadable sample file,
so that I can prepare my external LLM performance data correctly before uploading it for comparison with platform data.

## Acceptance Criteria

1. **Format documentation** — `docs/csv-import-format.md` documents required columns: `project_name`, `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`; optional columns: `project_description`, `prompt`, `experiment_description`, `iteration_description`, `tool_name`, `tool_input`, `tool_output`; timestamps as ISO-8601 (`2026-06-18T10:00:00Z`).

2. **Field mapping & merge semantics** — Each CSV column maps 1:1 to `CreateInteractionRequest` / `ToolCallRequest` fields. Doc explains **create-or-merge by project name**:
   - **New project** (`project_name` not in DB) → create project, then import hierarchy + interactions
   - **Existing project** (`project_name` matches by `normalised_name`) → merge rows into that project via existing `findOrCreate` chain (`ProjectService` → `ExperimentService` → `IterationService` → ingest)
   - A single CSV file MAY contain rows for **multiple projects** (new and existing mixed)

3. **Sample CSV file** — `src/main/resources/samples/project-performance-import-template.csv` exists with header row + **≥5 data rows** demonstrating:
   - Rows for a **new** project (`my-external-project`)
   - Rows for an **existing** project name (e.g. `Sample Demo` — matches sample-data naming if present, documented in csv-import-format.md)
   - One experiment with two iterations suitable for Comparison testing

4. **Download endpoint** — `GET /api/projects/import/csv-template` returns the template with `Content-Type: text/csv` and `Content-Disposition: attachment; filename="project-performance-import-template.csv"`.

5. **Public access (FR10)** — Template download works **without** `X-API-Key`. Update `ApiKeyAuthFilter` to permit unauthenticated `GET /api/projects/import/csv-template` only.

6. **Tests** — Controller test verifies: 200 response, correct content-type, body contains `project_name` header + sample rows for new and existing project examples. No auth header required.

## Tasks / Subtasks

- [ ] Create `docs/csv-import-format.md` (AC: 1, 2)
  - [ ] Document required/optional columns with types and examples
  - [ ] Include mapping table to `CreateInteractionRequest` fields
  - [ ] Document create-or-merge rules for `project_name` (new vs existing)
  - [ ] Document multi-project CSV support (rows can target different projects)
  - [ ] Document tool columns: `tool_name`, `tool_input` (JSON), `tool_output` (JSON)
- [ ] Create sample CSV resource (AC: 3)
  - [ ] Add `src/main/resources/samples/project-performance-import-template.csv`
  - [ ] Include rows for new project + existing project name; 2 iterations; 2+ models
- [ ] Add `ProjectImportController` (AC: 4, 5)
  - [ ] `GET /api/projects/import/csv-template` — load from classpath template resource
  - [ ] Return `ResponseEntity<Resource>` with proper headers (raw file download, not SuccessEnvelope)
- [ ] Update auth filter (AC: 5)
  - [ ] In `ApiKeyAuthFilter`, skip auth for `GET /api/projects/import/csv-template` only
- [ ] Add controller test (AC: 6)
  - [ ] `ProjectImportControllerTest` with `@WebMvcTest`, no API key header, assert 200 + CSV content includes `project_name`
- [ ] Update brownfield docs index (optional but recommended)
  - [ ] Add link to `docs/csv-import-format.md` in `docs/index.md` under Generated Documentation

## Dev Notes

### Epic context

This is **Story 1.1 of Epic 1: CSV Import & Cross-Project Comparison**. Subsequent stories depend on this format:

| Story | Depends on 1.1 |
|-------|----------------|
| 1.2 Backend import API | Parses CSV using columns defined here |
| 1.3 Upload UI | Links to sample download + format help |
| 1.4 Comparison views | Sample CSV structured for iteration comparison |

**Do NOT implement upload/parse logic in this story** — scope is documentation + sample file + download endpoint only.

### API path design (project performance data import)

CSV rows carry **`project_name`** — upload is **not** scoped to `{projectId}` in the URL. The API namespace reflects **project-level import with create-or-merge**:

| Method | Path | Auth | Story | Purpose |
|--------|------|------|-------|---------|
| `GET` | `/api/projects/import/csv-template` | Public | **1.1** | Download CSV template (includes `project_name` column) |
| `POST` | `/api/projects/import/csv` | API key | 1.2 | Upload CSV — create new projects or merge into existing by name |

**Why not `/api/projects/{projectId}/...`?**  
The sheet defines the project. `{projectId}` would force a single target and ignore rows meant for other projects. Upload path is collection-level under `projects/import`.

**Merge behavior (Story 1.2, documented here):**
- Reuse `ProjectService.findOrCreate(name, description)` — same as single-row ingest [Source: `InteractionService.ingest()`]
- Existing project → append experiments/iterations/interactions under that project
- New project → create then append
- Response summary SHOULD include per-project counts: `{ projectName, created: boolean, rowsImported, rowsFailed }`

### Architecture compliance

- **Package:** `com.llmanalytics.api.controller.ProjectImportController` (new)
- **Base mapping:** `@RequestMapping("/api/projects/import")`
- **Pattern:** Follow `AdminController` / `ProjectController` — `@RestController`, constructor injection
- **Exception:** Sample download returns **raw CSV bytes**, NOT `SuccessEnvelope` — file downloads are the established exception to the envelope pattern
- **Auth:** `ApiKeyAuthFilter` currently blocks all `/api/**` except actuator health — add explicit bypass for sample GET only [Source: `ApiKeyAuthFilter.java`]
- **No Flyway migration** needed for this story
- **No frontend changes** in this story (Import page is Story 1.3)

### CSV column spec (implement exactly — Story 1.2 will consume this)

| Column | Required | Maps to | Notes |
|--------|----------|---------|-------|
| `project_name` | Yes | `CreateInteractionRequest.projectName` | max 255 chars; **create or merge** by normalised name |
| `project_description` | No | `CreateInteractionRequest.projectDescription` | used only when creating new project |
| `experiment_name` | Yes | `CreateInteractionRequest.experimentName` | max 255 chars |
| `iteration_name` | Yes | `CreateInteractionRequest.iterationName` | max 255 chars |
| `model` | Yes | `CreateInteractionRequest.model` | max 100 chars |
| `tokens_in` | Yes | `CreateInteractionRequest.tokensIn` | integer ≥ 0 |
| `tokens_out` | Yes | `CreateInteractionRequest.tokensOut` | integer ≥ 0 |
| `started_at` | Yes | `CreateInteractionRequest.startedAt` | ISO-8601 OffsetDateTime |
| `ended_at` | Yes | `CreateInteractionRequest.endedAt` | ISO-8601, must be ≥ started_at |
| `prompt` | No | `CreateInteractionRequest.prompt` | stored gzip-compressed on ingest |
| `experiment_description` | No | `CreateInteractionRequest.experimentDescription` | |
| `iteration_description` | No | `CreateInteractionRequest.iterationDescription` | |
| `tool_name` | No | `ToolCallRequest.toolName` | if present, creates one tool call |
| `tool_input` | No | `ToolCallRequest.inputArguments` | JSON object string, e.g. `{"query":"test"}` |
| `tool_output` | No | `ToolCallRequest.output` | JSON object string |

[Source: `CreateInteractionRequest.java`, `ToolCallRequest.java`]

### Sample CSV content guidance

Create realistic demo data aligned with existing `SampleDataLoader` patterns:

```
project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at,prompt,tool_name,tool_input,tool_output
my-external-project,csv-demo-experiment,baseline-run,gpt-4o,850,420,2026-06-01T10:00:00Z,2026-06-01T10:00:03Z,"Summarize quarterly results",,,
my-external-project,csv-demo-experiment,baseline-run,gpt-4o,1200,680,2026-06-01T11:00:00Z,2026-06-01T11:00:05Z,"Analyze sales trends",search,"{""query"":""Q1 sales""}","{""results"":3}"
Sample Demo,csv-demo-experiment,optimized-run,gpt-4o,600,310,2026-06-02T10:00:00Z,2026-06-02T10:00:02Z,"Summarize quarterly results (concise)",,,
Sample Demo,csv-demo-experiment,optimized-run,claude-3-5-sonnet,580,290,2026-06-02T11:00:00Z,2026-06-02T11:00:02Z,"Summarize quarterly results (concise)",,,
```

Minimum 5 data rows; include at least one **new** project name and one **existing** project name (document which sample project exists after `POST /api/admin/sample-data`).

### Implementation sketch

```java
@RestController
@RequestMapping("/api/projects/import")
@RequiredArgsConstructor
public class ProjectImportController {

    @GetMapping("/csv-template")
    public ResponseEntity<Resource> downloadCsvTemplate() {
        Resource resource = new ClassPathResource("samples/project-performance-import-template.csv");
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"project-performance-import-template.csv\"")
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(resource);
    }
}
```

**ApiKeyAuthFilter change** (before auth check):

```java
if ("GET".equals(request.getMethod())
        && "/api/projects/import/csv-template".equals(requestUri)) {
    filterChain.doFilter(request, response);
    return;
}
```

### Testing requirements

- **New test:** `src/test/java/com/llmanalytics/api/ProjectImportControllerTest.java`
- Use `@WebMvcTest(ProjectImportController.class)` — test `GET /api/projects/import/csv-template` without `X-API-Key` header
- Assert: status 200, content-type contains `text/csv`, body contains `project_name` header and both `my-external-project` and `Sample Demo` example rows
- Run: `mvn test -Dtest=ProjectImportControllerTest`

### Critical don't-miss rules

- Do NOT add POST import endpoint — that's Story 1.2 (`POST /api/projects/import/csv`)
- Do NOT add React Import page — that's Story 1.3
- **DO include `project_name` in CSV** — create-or-merge is driven by sheet content, not UI project picker
- Do NOT use `{projectId}` in upload path — project identity comes from CSV rows
- Do NOT wrap CSV download in `SuccessEnvelope`
- Do NOT require API key for template download (FR10)
- Do NOT change `InteractionService` in this story

### Project Structure Notes

```
NEW  docs/csv-import-format.md
NEW  src/main/resources/samples/project-performance-import-template.csv
NEW  src/main/java/com/llmanalytics/api/controller/ProjectImportController.java
UPD  src/main/java/com/llmanalytics/config/ApiKeyAuthFilter.java
NEW  src/test/java/com/llmanalytics/api/ProjectImportControllerTest.java
OPT  docs/index.md (add csv-import-format link)
```

### References

- [Source: _bmad-output/planning-artifacts/epics.md#Story 1.1]
- [Source: _bmad-output/project-context.md — SuccessEnvelope, ApiKeyAuth, package layout]
- [Source: docs/api-contracts-backend.md — existing API patterns]
- [Source: src/main/java/com/llmanalytics/api/dto/CreateInteractionRequest.java]
- [Source: src/main/java/com/llmanalytics/api/dto/ToolCallRequest.java]
- [Source: src/main/java/com/llmanalytics/config/ApiKeyAuthFilter.java]
- [Source: src/main/java/com/llmanalytics/api/controller/AdminController.java — controller pattern]

## Dev Agent Record

### Agent Model Used

{{agent_model_name_version}}

### Debug Log References

### Completion Notes List

### File List
