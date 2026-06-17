## Why

The platform can ingest LLM performance data via REST API and load demo data, but there is no way for analysts to bring in **another project's** run data from a file and compare it side-by-side with their **home project**. The original product vision included web-based upload; this change delivers that workflow using business-meaningful APIs (`peer-projects`, `cross-project-comparison`) rather than generic technical paths.

## What Changes

- Add **CSV import** for peer (other) project performance data via `POST /api/peer-projects/import`
- Add **downloadable import template** via `GET /api/peer-projects/import-template`
- Add **cross-project comparison** endpoint `GET /api/cross-project-comparison` supporting home vs peer iteration selection
- Add **upload UI** in the web app: file picker, validation preview, import result summary, link to comparison view
- Ship a **sample CSV template** documenting required columns and ISO-8601 date format
- Extend the **Comparison page** to distinguish home project iterations from peer project iterations
- Reuse existing ingest pipeline (`InteractionService.ingest`) for row persistence and hierarchy auto-creation

## Capabilities

### New Capabilities

- `peer-project-import`: Import another project's LLM performance runs from CSV, including template download, validation, partial-success reporting, and persistence into the existing Project → Experiment → Iteration hierarchy
- `cross-project-comparison`: Compare aggregated metrics across iterations selected from a home project and a peer project, exposed via a dedicated API and Comparison page UX

### Modified Capabilities

<!-- No existing openspec/specs capabilities to modify -->

## Impact

- **Backend**: New `PeerProjectController` (or equivalent), CSV parsing service, bulk ingest orchestration, new `CrossProjectComparisonController` or extension of comparison layer; possible DTO additions for import results
- **Frontend**: Upload component (header or Comparison page), `peerProjectService`, updates to `Comparison.tsx` and `comparisonService.ts` for cross-project flow
- **APIs**: New routes under `/api/peer-projects/*` and `/api/cross-project-comparison`; existing `GET /api/comparison` remains for same-scope iteration comparison (**non-breaking**)
- **Tests**: MockMVC tests for import and cross-project comparison; Vitest tests for upload UI; integration test for CSV → DB → comparison round-trip
- **Static assets**: Sample CSV served from API or `frontend/public/`
