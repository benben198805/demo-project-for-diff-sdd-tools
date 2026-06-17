## 1. Backend — project filter on interaction list

- [x] 1.1 Add `projectId` predicate to `InteractionQueryService.buildSpec` using a subquery through Iteration → Experiment at `src/main/java/com/llmanalytics/domain/service/InteractionQueryService.java`
- [x] 1.2 Add unit test `findAll_projectIdFilter_buildSpec` in `src/test/java/com/llmanalytics/service/InteractionQueryServiceTest.java` verifying repository is called when `projectId` is set

## 2. Frontend — wire project context

- [x] 2.1 Update `InteractionsList.tsx` to read `selectedProjectId` from `useProjectContext()` and pass `projectId` into `useInteractions` filters (omit when null/empty)
- [x] 2.2 Reset `page` to 0 when `selectedProjectId` changes (`useEffect`)

## 3. Tests

- [x] 3.1 Extend `Interactions.test.tsx`: mock `ProjectContext` with a selected project ID and assert `listInteractions` is called with `projectId`
- [x] 3.2 Add test case for "All Projects" (null project ID) asserting `projectId` is not passed
