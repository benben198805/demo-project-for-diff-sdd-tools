# Phase 5: Cross-Project Comparison UX - Research

**Researched:** 2026-06-18
**Domain:** React Comparison page multi-project iteration selection + ProjectResponse.sourceType badges
**Confidence:** HIGH

<user_constraints>
## User Constraints (from PROJECT.md + Phase 1–4 outcomes)

**CRITICAL:** No CONTEXT.md — decisions from PROJECT.md, REQUIREMENTS.md, `.planning/research/PITFALLS.md`.

### Locked Decisions
- **Reuse existing Comparison page** — no new route or comparison UI shell
- **Backend already supports cross-project IDs** — `ComparisonService.compare(List<UUID>)` validates iteration existence only; no project constraint
- **`ProjectResponse.sourceType`** exposed since Phase 1 (`OWN` | `EXTERNAL`)
- **Core UAT:** compare one own iteration vs one external/benchmark iteration; charts must render

### Claude's Discretion
- UX pattern: **comparison basket** — user adds iterations from multiple project/experiment picks into a tag list, then compares when basket ≥ 2
- Fix Comparison projects fetch to use paginated `/projects?size=100` + `.content` (matches `ProjectSelector.tsx`; current `/projects` unwrap is incorrect)
- Chart/table labels: disambiguate with `projectName · iterationName` when iterations span projects
- EXTERNAL badge: Ant Design `Tag color="orange"` in project Select options + basket tags

### Deferred Ideas (OUT OF SCOPE)
- Flat global iteration search endpoint — not needed for MVP
- `source_type` filter toggle on project list (IMP-11) — v2
- Dedicated baseline/candidate two-column layout — basket is sufficient
</user_constraints>

<research_summary>
## Summary

Phase 5 unblocks the core product value: comparing own project iterations against imported external benchmarks. The backend comparison API already accepts arbitrary iteration UUIDs. The blocker is entirely frontend: `Comparison.tsx` cascades within one project tree and does not surface `sourceType`.

**UX:** Keep project → experiment → iteration cascade for discovery, but add **"Add to comparison"** to accumulate iterations from multiple projects in a basket (Ant Design `Tag` list with remove). Compare when basket has ≥ 2 unique iteration IDs. Pass basket IDs to existing `useComparison` hook.

**05-01** fixes project loading + EXTERNAL badges. **05-02** implements basket multi-project selection. **05-03** adds integration test proving `/api/comparison?iterationIds=` works with mixed own/external iteration IDs and extends frontend tests.
</research_summary>

<existing_code>
## Current Comparison.tsx Constraints

| Issue | Detail |
|-------|--------|
| Single-project cascade | `selectedIterationIds` cleared when project changes — cannot mix projects |
| Projects API | Uses `GET /projects` expecting array; API returns `Page` with `content` |
| No sourceType UI | Options map `{ label: p.name, value: p.id }` only |

## Backend (no changes required)

| Symbol | Behavior |
|--------|----------|
| `GET /api/comparison?iterationIds=` | Returns metrics for any valid iteration UUIDs |
| `ComparisonService.compare` | No project-id validation |

## Reference Patterns

| Pattern | Location |
|---------|----------|
| Paginated projects fetch | `ProjectSelector.tsx` — `/projects?size=100`, `unwrap(res).content` |
| sourceType in JSON | `ProjectControllerTest`, `ProjectSourceTypeApiIntegrationTest` |
| useComparison hook | `hooks/useComparison.ts` — enabled when iterationIds.length >= 2 |
</existing_code>

<phase_plan_sketch>
| Plan | Wave | Delivers |
|------|------|----------|
| 05-01 | 1 | Fix projects fetch; EXTERNAL badges in Comparison project Select |
| 05-02 | 2 | Comparison basket UX — multi-project iteration accumulation |
| 05-03 | 3 | Cross-project integration test + frontend verification tests |
</phase_plan_sketch>

---
*Phase: 05-cross-project-comparison-ux*
*Research complete — ready for planning*
