# Milestones

## v1.0 CSV Import & Cross-Project Comparison (Shipped: 2026-06-18)

**Phases completed:** 5 phases, 15 plans, 6 tasks

**Key accomplishments:**

- Flyway V3 adds source_type discriminator with composite (normalised_name, source_type) uniqueness and JPA mapping
- Service layer composite find-or-create wires sourceType through ingest without breaking REST defaults
- Project list and detail APIs expose sourceType; frontend type contract updated for Phase 5
- Streaming CSV parser with Commons CSV, header validation, ISO-8601 dates, and UTF-8 BOM handling
- ImportService orchestrates partial-success CSV ingest via InteractionService.ingest()
- Unit tests and CSV fixtures cover valid parse, header rejection, partial success, and date validation
- Multipart CSV upload at POST /api/import/csv with SuccessEnvelope-wrapped ImportResultResponse and WebMvcTest coverage
- Downloadable sample CSV template at GET /api/import/sample.csv with own and external source_type examples
- Spring multipart 10MB config and Testcontainers integration tests for CSV upload and sample download
- Frontend importService and useCsvImport hook for multipart CSV upload against Phase 3 API
- CsvUpload component with Ant Design Upload, import summary alert, and row-level error table
- Dashboard wired with CsvUpload, sample CSV download link, and React Query cache refresh on import
- comparisonUtils helpers and paginated project loading with EXTERNAL badges on Comparison page
- Comparison basket UX enabling cross-project iteration selection with disambiguated metrics labels
- Cross-project comparison verified via Testcontainers integration test and frontend chart tests

---
