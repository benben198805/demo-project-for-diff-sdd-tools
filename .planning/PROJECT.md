# LLM Performance Analytics — CSV Import & Cross-Project Comparison

## What This Is

An extension of the LLM Performance Analytics Platform (Spring Boot + React) that lets users bulk-import interaction telemetry via CSV from the Dashboard, including both their own project data and external benchmark exports. Imported data lands in the same project → experiment → iteration → interaction hierarchy as the REST API ingest path, and users compare own vs external iterations on the Comparison page via a multi-project basket UX.

## Core Value

Users can upload CSV files (with a clear sample format) to import their project and external benchmark data in one place, then immediately compare performance metrics side-by-side without manual API calls.

## Current State (v1.0 — shipped 2026-06-18)

**Shipped capabilities:**

- Project `source_type` (OWN/EXTERNAL) with composite uniqueness on `(normalised_name, source_type)`
- Streaming CSV import with partial success, row-level errors, and 10 MB limit
- `POST /api/import/csv` and `GET /api/import/sample.csv` API endpoints
- Dashboard CSV upload UI with progress, error table, sample download, cache refresh
- Cross-project comparison basket on Comparison page with external badges and disambiguated chart labels
- 21/21 v1 requirements complete; UAT 6/6 passed for Phase 5

**Stack:** Spring Boot 3.3, Java 21, React 18, Vite, PostgreSQL 16, Docker Compose

## Requirements

### Validated (v1.0)

- ✓ Ingest LLM interaction telemetry via REST API — pre-existing
- ✓ Project → Experiment → Iteration → Interaction hierarchy — pre-existing
- ✓ Dashboard charts and Comparison page — pre-existing
- ✓ Project `source_type` (OWN/EXTERNAL) with composite uniqueness — v1.0 Phase 1
- ✓ CSV bulk import via Dashboard with sample template — v1.0 Phases 2–4
- ✓ Cross-project iteration comparison (own vs external) — v1.0 Phase 5
- ✓ Upload feedback with row-level errors and cache invalidation — v1.0 Phase 4

### Active (next milestone)

- [ ] Error report CSV download for failed import rows (IMP-09)
- [ ] Max row count enforcement per upload (IMP-10)
- [ ] Filter project list by `source_type` on Dashboard/Comparison (IMP-11)
- [ ] Idempotent re-import via optional `external_id` column (IMP-12)
- [ ] Async background import with job polling (IMP-13)

### Out of Scope

- Pre-aggregated-only CSV (iteration averages without interaction rows) — full import matches API granularity
- Column mapping wizard — fixed schema with sample CSV
- Ephemeral comparison-only datasets — full persist for single source of truth
- Multi-format import (JSON, Excel) — CSV-only for v1; REST API for programmatic ingest
- Dual upload buttons — `source_type` column in CSV
- Dedicated new comparison UI — extended existing Comparison page
- Live LLM provider integration — platform stores uploaded metrics only
- Per-user upload permissions / RBAC — single shared API key retained
- Import rollback / undo batch — no import-batch tracking in v1

## Context

**Brownfield base:** Monolithic Spring Boot 3.3 + embedded React SPA, PostgreSQL, Docker Compose. Originally a spec-kit demo; v1.0 added CSV import and cross-project comparison.

**User workflow:**

1. Download sample CSV or prepare own/external export
2. Upload from Dashboard (mark source via `source_type` column)
3. Add iterations from multiple projects to Comparison basket and compare metrics

## Constraints

- Extend existing Spring Boot + React stack
- CSV import reuses `InteractionService.ingest()` — no parallel schema
- Sample CSV and parser match `CreateInteractionRequest` fields
- Upload on Dashboard; comparison on existing Comparison page
- API key auth for `/api/**` including import

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Full import (not comparison-only ephemeral data) | Persist and select like API-ingested projects | ✓ Shipped v1.0 |
| CSV `source_type` column for own vs external | Column-based labeling over dual upload flows | ✓ Shipped v1.0 |
| Upload on Dashboard, compare on Comparison page | Import near charts; reuse comparison UI | ✓ Shipped v1.0 |
| Interaction-level CSV rows (match API ingest) | Existing API field model | ✓ Shipped v1.0 |
| Comparison basket UX for cross-project select | Backend already supports mixed iteration IDs | ✓ Shipped v1.0 Phase 5 |
| Composite `(normalised_name, source_type)` uniqueness | Same name, different source types stay separate | ✓ Shipped v1.0 Phase 1 |

## Next Milestone Goals

Potential v1.1 themes (from deferred requirements):

- Import quality: error report CSV, row limits, idempotent re-import
- UX polish: filter projects by source type
- Scale: async background import for large files

Run `/gsd-new-milestone` to define scope and requirements.

---
*Last updated: 2026-06-18 after v1.0 milestone*
