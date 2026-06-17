# Tasks: CSV Data Upload for Project Comparison

**Input**: Design documents from `/specs/002-csv-data-upload/`  
**Prerequisites**: plan.md ✅, spec.md ✅, research.md ✅, data-model.md ✅, contracts/openapi.yaml ✅, quickstart.md ✅

**Tests**: Included per project constitution (Principle II: Testing Standards) — JUnit 5 + Mockito + TestContainers for backend; Vitest + React Testing Library + axe-core for frontend.

**Organization**: Tasks grouped by user story (P1 → P4) to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story?] Description with file path`

- **[P]**: Can run in parallel (different files, no pending dependencies within phase)
- **[Story]**: User story label (US1–US4) — required for US phases only
- Exact file paths are included in every task description

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Add CSV parsing dependency, sample resource, and shared API types for the new feature

- [ ] T001 Add Apache Commons CSV dependency `org.apache.commons:commons-csv:1.11.0` to `pom.xml`
- [ ] T002 [P] Create sample CSV template with ≥ 5 rows, 2+ iterations, 2+ models, and one `tools_called` JSON example per `data-model.md` at `src/main/resources/samples/interaction-import-sample.csv`
- [ ] T003 [P] Add TypeScript interfaces `CsvImportError`, `CsvImportResponse`, and `IterationOptionResponse` to `frontend/src/types/api.ts` matching `specs/002-csv-data-upload/contracts/openapi.yaml`
- [ ] T004 [P] Create Java records `CsvImportError`, `CsvImportResponse`, and `IterationOptionResponse` at `src/main/java/com/llmanalytics/api/dto/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: CSV parsing, validation, and import orchestration shared by all upload user stories

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [ ] T005 Create `CsvHeaderValidator` validating required headers (`experiment_name`, `iteration_name`, `model`, `tokens_in`, `tokens_out`, `started_at`, `ended_at`), duplicate headers, empty file, and row/size limits (5,000 rows / 10 MB) at `src/main/java/com/llmanalytics/domain/service/csv/CsvHeaderValidator.java`
- [ ] T006 [P] Create `CsvRowValidator` with row-level rules (effective project name, required fields, integer tokens, ISO 8601 timestamps, `ended_at >= started_at`, field lengths) at `src/main/java/com/llmanalytics/domain/service/csv/CsvRowValidator.java`
- [ ] T007 [P] Create `CsvRowMapper` mapping a CSV record to `CreateInteractionRequest` including project-name resolution (row `project_name` overrides `defaultProjectName`) and Jackson deserialization of `tools_called` JSON array at `src/main/java/com/llmanalytics/domain/service/csv/CsvRowMapper.java`
- [ ] T008 Implement `CsvImportService.importCsv(MultipartFile file, String defaultProjectName)` — stream-parse with Commons CSV, validate file/headers, loop rows calling `InteractionService.ingest`, accumulate `projectCounts` and `errors`, return `CsvImportResponse` at `src/main/java/com/llmanalytics/domain/service/CsvImportService.java` (depends on T005–T007)
- [ ] T009 [P] Create unit tests for `CsvHeaderValidator` covering missing headers, duplicate headers, row limit exceeded at `src/test/java/com/llmanalytics/service/csv/CsvHeaderValidatorTest.java`
- [ ] T010 [P] Create unit tests for `CsvRowMapper` and `CsvRowValidator` covering project-name precedence, malformed `tools_called` JSON, missing project name, invalid timestamps at `src/test/java/com/llmanalytics/service/csv/CsvRowMapperTest.java` and `src/test/java/com/llmanalytics/service/csv/CsvRowValidatorTest.java`

**Checkpoint**: Foundation complete — CSV parse/validate/map pipeline ready. User story phases can begin.

---

## Phase 3: User Story 1 — Upload Project Data via CSV (Priority: P1) 🎯 MVP

**Goal**: Users upload a valid CSV from the dashboard modal; interactions are imported into the platform hierarchy and appear in the dashboard and interactions list. Partial row failures are supported.

**Independent Test**: Upload a CSV with `defaultProjectName=My Project` via `POST /api/llm-perf-analytics/interaction-csv/upload`; verify 200 response with `importedRows > 0`, interactions visible via `GET /api/interactions`, and dashboard metrics update for that project.

### Tests for User Story 1 (REQUIRED per constitution — Principle II) ✅

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [ ] T011 [P] [US1] Create unit tests for `CsvImportService` covering happy path, partial row failure, append to existing project, and file-level rejection at `src/test/java/com/llmanalytics/service/CsvImportServiceTest.java`
- [ ] T012 [P] [US1] Create MockMVC tests for `POST /api/llm-perf-analytics/interaction-csv/upload` (valid CSV → 200, missing headers → 400, invalid API key → 401) at `src/test/java/com/llmanalytics/api/InteractionCsvControllerTest.java`
- [ ] T013 [US1] Create TestContainers integration test uploading `interaction-import-sample.csv` and verifying interaction count and hierarchy auto-creation at `src/test/java/com/llmanalytics/integration/CsvImportIntegrationTest.java`

### Implementation for User Story 1

- [ ] T014 [US1] Implement `InteractionCsvController` with `@RequestMapping("/api/llm-perf-analytics/interaction-csv")` and `POST /upload` accepting `multipart/form-data` (`file`, `defaultProjectName`) delegating to `CsvImportService` at `src/main/java/com/llmanalytics/api/controller/InteractionCsvController.java`
- [ ] T015 [P] [US1] Create `uploadInteractionCsv(file, defaultProjectName)` using Axios `FormData` calling `POST /api/llm-perf-analytics/interaction-csv/upload` at `frontend/src/services/interactionCsvService.ts`
- [ ] T016 [P] [US1] Create `CsvUploadModal` component with file picker, default project name input, submit handler, and basic success summary at `frontend/src/components/CsvUploadModal/CsvUploadModal.tsx`
- [ ] T017 [US1] Add **Upload CSV** button to dashboard header opening `CsvUploadModal`; invalidate TanStack Query keys `['projects']`, `['interactions']`, and dashboard queries on successful upload at `frontend/src/pages/Dashboard/Dashboard.tsx`

**Checkpoint**: User Story 1 MVP — upload CSV from dashboard and see data in interactions list/dashboard

---

## Phase 4: User Story 2 — Upload Reference Data & Cross-Project Comparison (Priority: P2)

**Goal**: Users upload reference/benchmark data under a separate project name and compare iterations from different projects side-by-side in the comparison view.

**Independent Test**: Upload two CSVs (or one multi-project CSV) for `My Project` and `Reference Benchmark`; open Comparison, select iterations from both projects, verify metrics table and charts render for ≥ 2 iterations.

### Tests for User Story 2 (REQUIRED per constitution — Principle II) ✅

- [ ] T018 [P] [US2] Create unit tests for `ComparisonService.listIterationCatalog()` returning composite labels at `src/test/java/com/llmanalytics/service/ComparisonServiceTest.java` (extend existing file)
- [ ] T019 [P] [US2] Create MockMVC test for `GET /api/llm-perf-analytics/comparison/iteration-catalog` (200 with labeled options) at `src/test/java/com/llmanalytics/api/ComparisonControllerTest.java` (extend existing file)
- [ ] T020 [P] [US2] Create Vitest tests for cross-project iteration multi-select rendering options with `Project / Experiment / Iteration` labels at `frontend/src/pages/Comparison/Comparison.test.tsx` (extend existing file)

### Implementation for User Story 2

- [ ] T021 [US2] Add `listIterationCatalog()` to `ComparisonService` with a single JOIN query across projects/experiments/iterations returning `IterationOptionResponse` list at `src/main/java/com/llmanalytics/domain/service/ComparisonService.java`
- [ ] T022 [US2] Add `GET /api/llm-perf-analytics/comparison/iteration-catalog` endpoint to `ComparisonController` at `src/main/java/com/llmanalytics/api/controller/ComparisonController.java`
- [ ] T023 [P] [US2] Add `fetchIterationCatalog()` to `frontend/src/services/comparisonService.ts` (or new file) calling the iteration-catalog endpoint
- [ ] T024 [US2] Refactor `Comparison.tsx` to replace project→experiment→iteration cascade with flat multi-select fed by iteration catalog; display composite labels in table/chart legends; keep `useComparison(selectedIterationIds)` unchanged at `frontend/src/pages/Comparison/Comparison.tsx`
- [ ] T025 [US2] Verify multi-project CSV upload populates distinct projects via row-level `project_name` or separate uploads; confirm `projectCounts` in `CsvImportResponse` lists both projects (no code change if T008 complete — add integration assertion in `CsvImportIntegrationTest.java`)

**Checkpoint**: User Stories 1 and 2 — upload reference data and compare across projects

---

## Phase 5: User Story 3 — Download Sample CSV Template (Priority: P3)

**Goal**: Users download a sample CSV from the upload modal showing all required/optional columns and example data.

**Independent Test**: Click **Download Sample CSV** in modal (or `GET /api/llm-perf-analytics/interaction-csv/sample`); verify headers, ≥ 5 rows, 2+ models; upload the downloaded file without modification → success.

### Tests for User Story 3 (REQUIRED per constitution — Principle II) ✅

- [ ] T026 [P] [US3] Add MockMVC test for `GET /api/llm-perf-analytics/interaction-csv/sample` returning `text/csv` with `Content-Disposition` attachment at `src/test/java/com/llmanalytics/api/InteractionCsvControllerTest.java`
- [ ] T027 [P] [US3] Add Vitest test verifying **Download Sample CSV** triggers download request at `frontend/src/components/CsvUploadModal/CsvUploadModal.test.tsx`

### Implementation for User Story 3

- [ ] T028 [US3] Add `GET /sample` to `InteractionCsvController` serving `classpath:samples/interaction-import-sample.csv` with `Content-Disposition: attachment; filename="llm-interaction-import-sample.csv"` at `src/main/java/com/llmanalytics/api/controller/InteractionCsvController.java`
- [ ] T029 [US3] Add `downloadSampleCsv()` to `frontend/src/services/interactionCsvService.ts` and **Download Sample CSV** link/button in `CsvUploadModal` at `frontend/src/components/CsvUploadModal/CsvUploadModal.tsx`

**Checkpoint**: Sample template downloadable and re-uploadable without format errors

---

## Phase 6: User Story 4 — Review Upload Progress and Results (Priority: P4)

**Goal**: Users see upload progress, per-project import breakdown, row-level error report, and client-side rejection of non-CSV files.

**Independent Test**: Upload a mixed valid/invalid CSV; verify loading state during upload, summary with per-project counts, inline error table with row numbers, and `.xlsx` blocked before upload.

### Tests for User Story 4 (REQUIRED per constitution — Principle II) ✅

- [ ] T030 [P] [US4] Add unit test for `CsvImportService` verifying 100% of failed rows appear in `errors` with correct row numbers at `src/test/java/com/llmanalytics/service/CsvImportServiceTest.java`
- [ ] T031 [P] [US4] Add Vitest tests for loading state (upload in progress disables submit), error report table rendering, and `beforeUpload` rejecting non-`.csv` files at `frontend/src/components/CsvUploadModal/CsvUploadModal.test.tsx`
- [ ] T032 [P] [US4] Add axe-core accessibility assertion for upload modal controls at `frontend/src/components/CsvUploadModal/CsvUploadModal.test.tsx`

### Implementation for User Story 4

- [ ] T033 [US4] Enhance `CsvUploadModal` with `Spin`/progress state during upload, disabled duplicate submit, per-project count breakdown in success `Alert`, and `Table` for row-level errors at `frontend/src/components/CsvUploadModal/CsvUploadModal.tsx`
- [ ] T034 [US4] Add `beforeUpload` handler rejecting non-CSV extensions with Ant Design `message.error` before any network request at `frontend/src/components/CsvUploadModal/CsvUploadModal.tsx`
- [ ] T035 [US4] Add post-upload action links (view dashboard, open comparison) in success summary at `frontend/src/components/CsvUploadModal/CsvUploadModal.tsx`

**Checkpoint**: Full upload UX with progress, errors, and navigation shortcuts

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Documentation, validation, and quality gates

- [ ] T036 [P] Merge new endpoints into `specs/001-llm-perf-analytics/contracts/openapi.yaml` or add cross-reference comment pointing to `specs/002-csv-data-upload/contracts/openapi.yaml`
- [ ] T037 Run full backend test suite `mvn test` and confirm coverage ≥ 80%
- [ ] T038 Run frontend tests `cd frontend && npm test -- --run` including new CsvUploadModal and Comparison tests
- [ ] T039 Run quickstart validation scenarios from `specs/002-csv-data-upload/quickstart.md` (sample download, upload, cross-project compare, partial failure)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — start immediately
- **Foundational (Phase 2)**: Depends on Phase 1 — **BLOCKS all user stories**
- **User Stories (Phase 3–6)**: All depend on Foundational completion
  - US1 (P1) → MVP; should complete first
  - US2 (P2) depends on US1 upload endpoint (same backend); comparison UI can parallel after T022
  - US3 (P3) depends on US1 controller existing (T014)
  - US4 (P4) depends on US1 modal shell (T016)
- **Polish (Phase 7)**: Depends on all desired user stories

### User Story Dependencies

| Story | Depends on | Independent test |
|-------|-----------|------------------|
| **US1 (P1)** | Foundational | Upload CSV → data in dashboard/list |
| **US2 (P2)** | US1 upload + Foundational | Two projects compared in Comparison view |
| **US3 (P3)** | US1 controller | Download sample → re-upload succeeds |
| **US4 (P4)** | US1 modal | Mixed CSV shows errors + progress UX |

### Within Each User Story

- Tests written first (must FAIL before implementation)
- Backend services before controllers
- Controllers before frontend services
- Frontend services before UI components
- Story checkpoint before next priority

### Parallel Opportunities

- **Phase 1**: T002, T003, T004 in parallel after T001
- **Phase 2**: T006, T007, T009, T010 in parallel after T005
- **US1 tests**: T011, T012 in parallel; T013 after T014
- **US2**: T018, T019, T020 in parallel; T023 parallel with T022
- **US3**: T026, T027 in parallel
- **US4**: T030, T031, T032 in parallel
- **Polish**: T036 parallel with test runs

---

## Parallel Example: User Story 1

```bash
# Tests first (parallel):
T011: src/test/java/com/llmanalytics/service/CsvImportServiceTest.java
T012: src/test/java/com/llmanalytics/api/InteractionCsvControllerTest.java

# Implementation (parallel after T014):
T015: frontend/src/services/interactionCsvService.ts
T016: frontend/src/components/CsvUploadModal/CsvUploadModal.tsx
```

---

## Parallel Example: User Story 2

```bash
# Backend + frontend API client in parallel:
T021: ComparisonService.listIterationCatalog()
T023: frontend/src/services/comparisonService.ts

# Then UI refactor:
T024: frontend/src/pages/Comparison/Comparison.tsx
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational
3. Complete Phase 3: User Story 1 (T011–T017)
4. **STOP and VALIDATE**: Upload CSV via dashboard; verify data in interactions list
5. Demo MVP

### Incremental Delivery

1. Setup + Foundational → CSV pipeline ready
2. US1 → Upload works (MVP)
3. US2 → Cross-project comparison
4. US3 → Sample template download
5. US4 → Full progress/error UX
6. Polish → quickstart validation

### Parallel Team Strategy

1. Team completes Setup + Foundational together
2. Once Foundational is done:
   - Developer A: US1 backend (T011–T014)
   - Developer B: US1 frontend (T015–T017)
3. After US1: Developer A → US2 backend; Developer B → US2 frontend + US3/US4 modal enhancements

---

## Notes

- API paths use project-specific namespace `/api/llm-perf-analytics/` (see research.md D-012)
- No database migrations required — reuses existing interaction ingest path
- `[P]` tasks = different files, no dependencies on incomplete tasks in same batch
- Commit after each task or logical group; stop at any checkpoint to validate story independently
