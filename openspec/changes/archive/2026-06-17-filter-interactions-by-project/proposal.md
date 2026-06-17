## Why

The platform already has a global **Project** selector in the header and the Dashboard respects it, but the **Interactions** list still loads interactions across all projects. This breaks FR-008b ("navigation and filtering must be scoped to the selected project") and makes it hard to investigate runs for a single product.

## What Changes

- Wire the Interactions page to `ProjectContext` so list queries pass `projectId` when a project is selected in the header
- Implement missing backend filtering for `projectId` on `GET /api/interactions` (parameter exists on `InteractionFilterParams` but is not applied in `InteractionQueryService.buildSpec`)
- Reset pagination to page 0 when the selected project changes
- When **All Projects** is selected (no project ID), show interactions from all projects (unchanged behaviour)
- Add/update tests for project-scoped interaction listing (backend unit test + frontend Vitest)

## Capabilities

### New Capabilities

- `interactions-project-filter`: Scope the Interactions list to the header-selected project via API and UI, aligned with Dashboard project scoping

### Modified Capabilities

<!-- No existing openspec/specs capabilities to modify -->

## Impact

- **Backend**: `InteractionQueryService.buildSpec` — add `projectId` predicate (subquery via Experiment → Iteration)
- **Frontend**: `InteractionsList.tsx` — consume `useProjectContext`, pass `projectId` into `useInteractions` filters
- **Tests**: `InteractionQueryServiceTest`, `Interactions.test.tsx` (and optional MockMVC test for `projectId` query param)
- **APIs**: No new endpoints; `GET /api/interactions?projectId=` behaviour fixed to match contract
