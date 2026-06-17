# LLM Performance Analytics — CSV Import & Cross-Project Comparison

## What This Is

An extension of the existing LLM Performance Analytics Platform (Spring Boot + React) that lets users bulk-import interaction telemetry via CSV from the Dashboard, including both their own project data and external benchmark or third-party project exports. Imported data lands in the same project → experiment → iteration → interaction hierarchy as the REST API ingest path, so users can compare their project against external datasets on the existing Comparison page.

## Core Value

Users can upload CSV files (with a clear sample format) to import their project and external benchmark data in one place, then immediately compare performance metrics side-by-side without manual API calls or re-entering data.

## Requirements

### Validated

- ✓ Ingest LLM interaction telemetry via REST API (`POST /api/interactions`) — existing
- ✓ Store data in Project → Experiment → Iteration → Interaction hierarchy — existing
- ✓ Dashboard with aggregated performance charts (tokens, latency, timeline, tool usage) — existing
- ✓ Iteration comparison view with bar/radar charts and metrics table — existing
- ✓ Interaction list with filtering — existing
- ✓ Sample data seeding for demo — existing
- ✓ API key authentication for `/api/**` — existing
- ✓ PostgreSQL persistence with Flyway migrations — existing
- ✓ Project `source_type` (OWN/EXTERNAL) persisted with composite uniqueness — Phase 1
- ✓ `ProjectService.findOrCreate` accepts source type for ingest paths — Phase 1
- ✓ Project list API returns `sourceType` on each project — Phase 1

### Active

- [ ] Dashboard CSV upload button for bulk data import
- [ ] CSV full import that creates the same entity hierarchy as API ingest (project, experiment, iteration, interaction)
- [ ] CSV `source_type` column to distinguish user's project data vs external/benchmark data
- [ ] CSV columns aligned with existing ingest fields (project name, experiment, iteration, model, tokens, timestamps, etc.)
- [ ] Downloadable sample CSV demonstrating the expected format
- [ ] Imported external/benchmark projects selectable alongside user's project on the Comparison page
- [ ] Clear upload feedback (success count, validation errors for bad rows)

### Out of Scope

- Pre-aggregated-only CSV import (averages without interaction rows) — user chose full import matching API granularity; aggregated-only deferred
- Live integration with LLM providers (OpenAI, Anthropic) — platform stores uploaded metrics only
- Multi-user authentication or per-user upload permissions — single shared API key model retained
- Dedicated new comparison UI — reuse existing Comparison page
- Comparison-only ephemeral datasets that skip database storage — user chose full import

## Context

**Existing codebase (brownfield):**
- Monolithic Spring Boot 3.3 + embedded React SPA, PostgreSQL, Docker Compose
- Ingest DTO: `CreateInteractionRequest` defines required fields (projectName, experimentName, iterationName, model, tokensIn, tokensOut, startedAt, endedAt, optional prompt/tools)
- Comparison page currently selects project → experiment → iterations from ingested data
- Codebase map available in `.planning/codebase/`
- Originally built as a spec-kit demo; this milestone adds CSV bulk import for cross-project benchmarking

**User workflow:**
1. Export or prepare CSV for their project and external benchmark/other-team data
2. Upload from Dashboard (marking source via CSV column)
3. Navigate to Comparison page to select their project iterations vs imported external project iterations

## Constraints

- **Tech stack**: Extend existing Spring Boot + React stack — no new runtime dependencies unless justified
- **Data model**: CSV import must reuse `InteractionService.ingest()` or equivalent logic — no parallel schema
- **Compatibility**: Sample CSV and parser must match fields in `CreateInteractionRequest`
- **UX**: Upload entry point on Dashboard; comparison on existing Comparison page
- **Security**: CSV upload protected by same API key auth as other `/api/**` endpoints

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Full import (not comparison-only ephemeral data) | User wants data persisted and selectable like API-ingested projects | — Pending |
| CSV `source_type` column for mine vs external | User chose column-based labeling over upload wizard or dual buttons | — Pending |
| Upload on Dashboard, compare on Comparison page | User wants import near charts; reuse proven comparison UI | — Pending |
| Interaction-level CSV rows (match API ingest) | User deferred to existing API field model | — Pending |
| Support both own-project and external/benchmark CSVs | User wants to compare against industry baselines and other teams' exports | — Pending |

## Evolution

This document evolves at phase transitions and milestone boundaries.

**After each phase transition** (via `/gsd-transition`):
1. Requirements invalidated? → Move to Out of Scope with reason
2. Requirements validated? → Move to Validated with phase reference
3. New requirements emerged? → Add to Active
4. Decisions to log? → Add to Key Decisions
5. "What This Is" still accurate? → Update if drifted

**After each milestone** (via `/gsd-complete-milestone`):
1. Full review of all sections
2. Core Value check — still the right priority?
3. Audit Out of Scope — reasons still valid?
4. Update Context with current state

---
*Last updated: 2026-06-17 after initialization*
