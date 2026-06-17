## Context

The app uses `ProjectContext` and a header `ProjectSelector` shared across pages. The Dashboard already passes `selectedProjectId` to its API calls. The Interactions page (`InteractionsList.tsx`) builds filter state without `projectId`, so `GET /api/interactions` returns data from all projects.

`InteractionFilterParams` already includes `projectId`, and `InteractionFilterState` in the frontend service already supports it, but `InteractionQueryService.buildSpec()` never applies a `projectId` predicate — only `model`, `iterationId`, date range, latency range, and `experimentId` (via subquery) are implemented.

## Goals / Non-Goals

**Goals:**

- Interactions list reflects the header-selected project
- Backend `GET /api/interactions?projectId=<uuid>` returns only interactions whose iteration belongs to an experiment under that project
- When no project is selected ("All Projects"), return interactions across all projects
- Reset list pagination when project selection changes
- Tests cover backend spec building and frontend query param wiring

**Non-Goals:**

- Adding a separate project dropdown on the Interactions page (reuse header selector)
- Changing Comparison page behaviour (already uses project context)
- New API endpoints or schema migrations

## Decisions

### D-1: Reuse header `ProjectContext` (no duplicate selector)

**Choice:** `InteractionsList` reads `selectedProjectId` from `useProjectContext()` and includes it in `useInteractions` filters.

**Rationale:** Matches Dashboard pattern and FR-008b; single source of truth for active project.

**Alternatives:** Local project dropdown on Interactions page — rejected as redundant.

### D-2: Implement `projectId` filter via JPA subquery

**Choice:** In `buildSpec`, when `projectId` is set, add a subquery:

```
interaction.iterationId IN (
  SELECT iteration.id FROM iteration
  JOIN experiment ON iteration.experimentId = experiment.id
  WHERE experiment.projectId = :projectId
)
```

Mirror the existing `experimentId` subquery pattern.

**Rationale:** Consistent with current `InteractionQueryService` approach; no repository changes.

### D-3: "All Projects" means omit `projectId` param

**Choice:** When `selectedProjectId` is `null` or empty string, do not send `projectId` to the API.

**Rationale:** Same as Dashboard; preserves ability to browse all interactions.

### D-4: Reset page index on project change

**Choice:** `useEffect` resets `page` to `0` when `selectedProjectId` changes.

**Rationale:** Avoid empty pages when filtered result set is smaller than current offset.

## Risks / Trade-offs

| Risk | Mitigation |
|---|---|
| Users expect Interactions to always filter even with "All Projects" | Document that "All Projects" shows everything; select a project to scope |
| `projectId` + `experimentId` both set | Apply both predicates (AND); experiment must belong to project |
| Stale React Query cache after project switch | `projectId` included in `queryKey` via filters object (already keyed on `filters`) |

## Migration Plan

1. Deploy backend fix (backward compatible — optional query param now works correctly)
2. Deploy frontend wiring
3. No data migration required

## Open Questions

None — behaviour aligns with existing Dashboard project scoping.
