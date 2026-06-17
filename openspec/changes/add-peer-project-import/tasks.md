## 1. Backend — DTOs and CSV parsing

- [ ] 1.1 Add OpenCSV (or Apache Commons CSV) dependency to `pom.xml` if not already present
- [ ] 1.2 Create `PeerProjectImportResponse`, `PeerProjectImportError`, and `CrossProjectIterationMetrics` DTOs at `src/main/java/com/llmanalytics/api/dto/` (include `homeProjectRowsImported` on import response)
- [ ] 1.3 Create `PeerProjectCsvParser` service: parse UTF-8 CSV, validate required headers, map rows to `CreateInteractionRequest`, collect per-row errors at `src/main/java/com/llmanalytics/domain/service/PeerProjectCsvParser.java`
- [ ] 1.4 Create unit tests for `PeerProjectCsvParser` covering valid rows, missing columns, bad dates, bad JSON in `tools_called`, and empty file at `src/test/java/com/llmanalytics/service/PeerProjectCsvParserTest.java`

## 2. Backend — Peer project import API

- [ ] 2.1 Create `PeerProjectImportService`: enforce 1000-row limit, accept optional `homeProjectId`, merge matching `project_name` rows into home project, call `InteractionService.ingest`, return `homeProjectRowsImported` in summary at `src/main/java/com/llmanalytics/domain/service/PeerProjectImportService.java`
- [ ] 2.2 Create unit tests for `PeerProjectImportService` covering full success, partial failure, home-project merge, 1000-row rejection, and ingest exception handling at `src/test/java/com/llmanalytics/service/PeerProjectImportServiceTest.java`
- [ ] 2.3 Implement `PeerProjectController` with `POST /api/peer-projects/import` (multipart `file`, optional `homeProjectId`) and `GET /api/peer-projects/import-template` (CSV attachment) at `src/main/java/com/llmanalytics/api/controller/PeerProjectController.java`
- [ ] 2.4 Add classpath resource or inline builder for `peer-project-import-template.csv` with headers and 2+ example rows at `src/main/resources/templates/peer-project-import-template.csv`
- [ ] 2.5 Create MockMVC tests for import (200 success, 422 missing columns, 413 over 1000 rows, 401 no API key, home project merge with `homeProjectId`) and template download (200 + Content-Disposition) at `src/test/java/com/llmanalytics/api/PeerProjectControllerTest.java`

## 3. Backend — Cross-project comparison API

- [ ] 3.1 Extend or wrap `ComparisonService` to annotate `IterationMetrics` with `role` (`home` | `peer`) based on which ID list each iteration came from
- [ ] 3.2 Implement `CrossProjectComparisonController` with `GET /api/cross-project-comparison?homeIterationIds=&peerIterationIds=` at `src/main/java/com/llmanalytics/api/controller/CrossProjectComparisonController.java`
- [ ] 3.3 Create MockMVC tests: 2 IDs across sides (200), 1 total ID (400), unknown ID (404) at `src/test/java/com/llmanalytics/api/CrossProjectComparisonControllerTest.java`
- [ ] 3.4 Add integration test: import CSV via peer-projects endpoint, then call cross-project-comparison and verify roles and metrics at `src/test/java/com/llmanalytics/integration/PeerProjectImportIntegrationTest.java`

## 4. Frontend — Services and types

- [ ] 4.1 Add `PeerProjectImportResponse`, `CrossProjectIterationMetrics` types to `frontend/src/types/api.ts`
- [ ] 4.2 Create `peerProjectService.ts` with `importPeerProject(file, homeProjectId?)` (pass selected home project from context) and `downloadImportTemplate()` at `frontend/src/services/peerProjectService.ts`
- [ ] 4.3 Extend `comparisonService.ts` with `fetchCrossProjectComparison(homeIds, peerIds)` calling `/cross-project-comparison` at `frontend/src/services/comparisonService.ts`

## 5. Frontend — Comparison page UX

- [ ] 5.1 Create `PeerProjectImport` component: Upload button (Ant Design `Upload`), template download link, import result display including `homeProjectRowsImported` when present; pass `homeProjectId` from `ProjectContext` at `frontend/src/components/PeerProjectImport.tsx`
- [ ] 5.2 Update `Comparison.tsx`: split selectors into Home project (experiment/iterations) and Peer project (project picker + experiment/iterations or post-import refresh); wire cross-project API when peer iterations selected
- [ ] 5.3 Update charts/table legends to show home vs peer role labels from API response
- [ ] 5.4 Add Vitest tests for `PeerProjectImport` (upload triggers API, template link, error display) at `frontend/src/components/PeerProjectImport.test.tsx`
- [ ] 5.5 Extend `Comparison.test.tsx` for cross-project flow with mocked home + peer iteration metrics

## 6. Documentation and polish

- [ ] 6.1 Update Dashboard `EmptyState` description to mention peer project CSV import on Comparison page
- [ ] 6.2 Verify `apiClient` supports `multipart/form-data` for import (override Content-Type on upload request only)
