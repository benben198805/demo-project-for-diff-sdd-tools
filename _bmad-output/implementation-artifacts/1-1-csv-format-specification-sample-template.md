# Story 1.1: CSV Format Specification & Sample Template

Status: ready-for-dev

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a **platform user**,
I want a documented CSV format and downloadable sample file,
so that I can prepare my external LLM performance data correctly before uploading it for comparison with platform data.

## Acceptance Criteria

1. **Format documentation** — `docs/csv-import-format.md` documents required columns: `experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`; optional columns: `prompt`, `experiment_description`, `iteration_description`, `tool_name`, `tool_input`, `tool_output`; timestamps as ISO-8601 (`2026-06-18T10:00:00Z`).

2. **Field mapping** — Each CSV column maps 1:1 to `CreateInteractionRequest` / `ToolCallRequest` fields. Doc states target **project is selected at upload time** (Story 1.3) — CSV does NOT include `project_name`; all rows import into the UI-selected project.

3. **Sample CSV file** — `src/main/resources/samples/interactions-sample.csv` exists with header row + **≥5 data rows**, multiple models, one experiment (`csv-demo-experiment`) with two iterations (`baseline-run`, `optimized-run`) suitable for Comparison testing.

4. **Download endpoint** — `GET /api/import/sample-csv` returns the sample file with `Content-Type: text/csv` and `Content-Disposition: attachment; filename="interactions-sample.csv"`.

5. **Public access (FR10)** — Sample download works **without** `X-API-Key` (per epic FR10). Update `ApiKeyAuthFilter` or `SecurityConfig` to permit unauthenticated `GET /api/import/sample-csv` only — do NOT open other `/api/**` routes.

6. **Tests** — Controller test verifies: 200 response, correct content-type, body contains header + sample rows. No auth header required for sample endpoint.

## Tasks / Subtasks

- [ ] Create `docs/csv-import-format.md` (AC: 1, 2)
  - [ ] Document required/optional columns with types and examples
  - [ ] Include mapping table to `CreateInteractionRequest` fields
  - [ ] Note: project comes from upload UI, not CSV
  - [ ] Document tool columns: single tool per row via `tool_name`, `tool_input` (JSON string), `tool_output` (JSON string) — Story 1.2 will parse these
- [ ] Create sample CSV resource (AC: 3)
  - [ ] Add `src/main/resources/samples/interactions-sample.csv`
  - [ ] 5+ rows: mix of gpt-4o and claude-3-5-sonnet, two iterations, realistic token/latency values
- [ ] Add `ImportController` (AC: 4, 5)
  - [ ] `GET /api/import/sample-csv` — load from classpath `samples/interactions-sample.csv`
  - [ ] Return `ResponseEntity<Resource>` with proper headers (not JSON envelope — raw file download)
- [ ] Update auth filter (AC: 5)
  - [ ] In `ApiKeyAuthFilter`, skip auth for `GET /api/import/sample-csv` only
- [ ] Add controller test (AC: 6)
  - [ ] `ImportControllerTest` with `@WebMvcTest`, no API key header, assert 200 + CSV content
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

### Architecture compliance

- **Package:** `com.llmanalytics.api.controller.ImportController` (new)
- **Pattern:** Follow `AdminController` / `ProjectController` — `@RestController`, constructor injection
- **Exception:** Sample download returns **raw CSV bytes**, NOT `SuccessEnvelope` — file downloads are the established exception to the envelope pattern
- **Auth:** `ApiKeyAuthFilter` currently blocks all `/api/**` except actuator health — add explicit bypass for sample GET only [Source: `ApiKeyAuthFilter.java`]
- **No Flyway migration** needed for this story
- **No frontend changes** in this story (Import page is Story 1.3)

### CSV column spec (implement exactly — Story 1.2 will consume this)

| Column | Required | Maps to | Notes |
|--------|----------|---------|-------|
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
experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at,prompt,tool_name,tool_input,tool_output
csv-demo-experiment,baseline-run,gpt-4o,850,420,2026-06-01T10:00:00Z,2026-06-01T10:00:03Z,"Summarize quarterly results",,,
csv-demo-experiment,baseline-run,gpt-4o,1200,680,2026-06-01T11:00:00Z,2026-06-01T11:00:05Z,"Analyze sales trends",search,"{""query"":""Q1 sales""}","{""results"":3}"
...
csv-demo-experiment,optimized-run,gpt-4o,600,310,2026-06-02T10:00:00Z,2026-06-02T10:00:02Z,"Summarize quarterly results (concise)",,,
csv-demo-experiment,optimized-run,claude-3-5-sonnet,580,290,2026-06-02T11:00:00Z,2026-06-02T11:00:02Z,"Summarize quarterly results (concise)",,,
```

Minimum 5 data rows, 2 iterations, 2+ models.

### Implementation sketch

```java
@RestController
@RequestMapping("/api/import")
@RequiredArgsConstructor
public class ImportController {

    @GetMapping("/sample-csv")
    public ResponseEntity<Resource> downloadSampleCsv() {
        Resource resource = new ClassPathResource("samples/interactions-sample.csv");
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"interactions-sample.csv\"")
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(resource);
    }
}
```

**ApiKeyAuthFilter change** (before auth check):

```java
if ("GET".equals(request.getMethod()) && "/api/import/sample-csv".equals(requestUri)) {
    filterChain.doFilter(request, response);
    return;
}
```

### Testing requirements

- **New test:** `src/test/java/com/llmanalytics/api/ImportControllerTest.java`
- Use `@WebMvcTest(ImportController.class)` — **do NOT** import SecurityConfig if sample endpoint is public via filter bypass; test without `X-API-Key` header
- Assert: status 200, content-type contains `text/csv`, body contains `experiment_name` header and `csv-demo-experiment`
- Run: `mvn test -Dtest=ImportControllerTest`

### Critical don't-miss rules

- Do NOT add POST import endpoint — that's Story 1.2
- Do NOT add React Import page — that's Story 1.3
- Do NOT include `project_name` in CSV — project selected at upload time
- Do NOT wrap CSV download in `SuccessEnvelope`
- Do NOT require API key for sample download (FR10)
- Do NOT change `InteractionService` in this story

### Project Structure Notes

```
NEW  docs/csv-import-format.md
NEW  src/main/resources/samples/interactions-sample.csv
NEW  src/main/java/com/llmanalytics/api/controller/ImportController.java
UPD  src/main/java/com/llmanalytics/config/ApiKeyAuthFilter.java
NEW  src/test/java/com/llmanalytics/api/ImportControllerTest.java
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
