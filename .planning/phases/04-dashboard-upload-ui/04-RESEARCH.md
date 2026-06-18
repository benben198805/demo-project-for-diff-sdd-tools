# Phase 4: Dashboard Upload UI - Research

**Researched:** 2026-06-18
**Domain:** React + Ant Design Upload + React Query mutation calling Phase 3 import API
**Confidence:** HIGH

<user_constraints>
## User Constraints (from PROJECT.md + Phase 3 outcomes)

**CRITICAL:** No CONTEXT.md — decisions from PROJECT.md, REQUIREMENTS.md, `.planning/research/`.

### Locked Decisions
- **Upload entry point on Dashboard** — primary user workflow per PROJECT.md
- **Backend endpoints exist:** `POST /api/import/csv`, `GET /api/import/sample.csv` (Phase 3)
- **API key via `X-API-Key`** — already on `apiClient` from `VITE_API_KEY`
- **Sample CSV download from API** — not hardcoded in frontend (Phase 3 DOC-01)
- **React Query cache invalidation** after successful import — dashboard + project lists must refresh
- **Row-level errors displayed** with row numbers from `ImportResultResponse.errors[]`

### Claude's Discretion
- Component location: `frontend/src/components/CsvUpload.tsx`
- Service: `frontend/src/services/importService.ts` + `frontend/src/hooks/useCsvImport.ts`
- Ant Design `Upload` with `customRequest` + `accept=".csv"` (no drag-drop required for MVP)
- Invalidate query keys: `['dashboard']`, `['projects']`, optionally `['interactions']`
- Success notification includes append-only re-upload warning (Pitfall P4)

### Deferred Ideas (OUT OF SCOPE)
- Cross-project Comparison UX — Phase 5
- Async import job polling — v2
- Error report CSV export — v2
- Client-side-only file size validation without server mirror — avoid (server enforces 10 MB)
</user_constraints>

<research_summary>
## Summary

Phase 4 completes the vertical slice: Dashboard users pick a `.csv` file, upload via multipart FormData to `/api/import/csv`, see imported/failed counts plus row errors, download the sample template from `/api/import/sample.csv`, and see refreshed charts after React Query invalidation.

Follow existing frontend conventions: `apiClient` + `SuccessEnvelope` unwrap, `useMutation` pattern from `EmptyState.tsx`, Ant Design components, Vitest + Testing Library tests mirroring `Dashboard.test.tsx`.

**Primary recommendation:** Wave 1 — types + importService + useCsvImport; Wave 2 — CsvUpload component; Wave 3 — Dashboard wiring + cache invalidation + tests.
</research_summary>

<existing_code>
## Phase 3 API Contract

| Endpoint | Method | Response |
|----------|--------|----------|
| /api/import/csv | POST multipart `file` | `SuccessEnvelope<ImportResultResponse>` |
| /api/import/sample.csv | GET | `text/csv` blob |

```typescript
interface ImportResultResponse {
  importedCount: number
  failedCount: number
  errors: ImportRowErrorResponse[]
}
interface ImportRowErrorResponse {
  rowNumber: number
  field: string | null
  message: string
}
```

## Frontend Patterns

| Pattern | Example |
|---------|---------|
| apiClient + unwrap | dashboardService.ts, ProjectSelector.tsx |
| useQuery dashboard keys | useDashboard.ts — `['dashboard', 'summary', filters]` |
| useMutation + invalidateQueries | EmptyState.tsx — `queryClient.invalidateQueries()` |
| Projects list key | ProjectSelector — `['projects']` |
| Vitest mocks | Dashboard.test.tsx |

## Pitfalls to Address

| Pitfall | Mitigation |
|---------|------------|
| Double-click upload (P4) | Disable Upload + mutation.isPending |
| CSV injection in error display (P9) | Render errors as plain text nodes; prefix `=`/`+` cells with `'` if copied |
| Re-upload duplicates (P4) | Success message notes append-only behavior |
</existing_code>

<phase_plan_sketch>
| Plan | Wave | Delivers |
|------|------|----------|
| 04-01 | 1 | importService.ts, api types, useCsvImport hook |
| 04-02 | 2 | CsvUpload component — Upload, progress, result summary, error list |
| 04-03 | 3 | Dashboard integration, sample link, cache invalidation, tests |
</phase_plan_sketch>

---
*Phase: 04-dashboard-upload-ui*
*Research complete — ready for planning*
