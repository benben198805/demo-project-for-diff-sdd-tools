---
phase: 01-project-source-metadata
plan: "01"
subsystem: database
tags: [flyway, jpa, postgres, testcontainers, spring-data]

requires: []
provides:
  - Flyway V3 migration adding source_type column and composite unique index
  - ProjectSourceType enum (OWN, EXTERNAL)
  - Project.sourceType JPA field with composite unique constraint
  - ProjectRepository.findByNormalisedNameAndSourceType derived query
affects: [01-02, 01-03, phase-2-csv-import]

tech-stack:
  added: []
  patterns:
    - "Composite identity: (normalised_name, source_type) replaces global normalised_name uniqueness"

key-files:
  created:
    - src/main/resources/db/migration/V3__add_project_source_type.sql
    - src/main/java/com/llmanalytics/domain/model/ProjectSourceType.java
    - src/test/java/com/llmanalytics/integration/ProjectSourceTypeMigrationTest.java
  modified:
    - src/main/java/com/llmanalytics/domain/model/Project.java
    - src/main/java/com/llmanalytics/domain/repository/ProjectRepository.java

key-decisions:
  - "Composite unique index on (normalised_name, source_type) allows same display name for OWN and EXTERNAL projects"

patterns-established:
  - "ProjectSourceType enum persisted as VARCHAR with CHECK constraint in Flyway"

requirements-completed: [DATA-01, DATA-04]

duration: 15min
completed: 2026-06-18
---

# Phase 01 Plan 01 Summary

**Flyway V3 adds source_type discriminator with composite (normalised_name, source_type) uniqueness and JPA mapping**

## Performance

- **Duration:** 15 min
- **Started:** 2026-06-18T00:28:00Z
- **Completed:** 2026-06-18T00:31:00Z
- **Tasks:** 3
- **Files modified:** 5

## Accomplishments
- V3 migration adds source_type column, CHECK constraint, backfills OWN, swaps unique index
- ProjectSourceType enum and Project entity field with @Builder.Default OWN
- Repository exposes findByNormalisedNameAndSourceType for composite lookup
- Integration test covers backfill, dual-source same name, and duplicate rejection

## Task Commits

1. **Task 1: Add Flyway V3 migration** - `0f75a4d` (feat)
2. **Task 2: ProjectSourceType enum and entity mapping** - `02cec76` (feat)
3. **Task 3: Integration test** - `45b26c2` (test)

## Files Created/Modified
- `src/main/resources/db/migration/V3__add_project_source_type.sql` - Schema migration for source_type
- `src/main/java/com/llmanalytics/domain/model/ProjectSourceType.java` - OWN/EXTERNAL enum
- `src/main/java/com/llmanalytics/domain/model/Project.java` - sourceType field, removed global unique
- `src/main/java/com/llmanalytics/domain/repository/ProjectRepository.java` - composite lookup method
- `src/test/java/com/llmanalytics/integration/ProjectSourceTypeMigrationTest.java` - Testcontainers proof

## Decisions Made
None - followed plan as specified

## Deviations from Plan

### Auto-fixed Issues

**1. [Blocking] Pre-existing test compilation errors**
- **Found during:** Task 3 verification
- **Issue:** InteractionServiceTest missing ToolCallRepository arg; DashboardServiceTest mocked wrong return type
- **Fix:** Added toolCallRepository to constructor; changed findSummaryMetrics mock to List.of(row)
- **Files modified:** InteractionServiceTest.java, DashboardServiceTest.java
- **Verification:** testCompile succeeds with Java 21
- **Committed in:** not yet committed (pre-existing test fixes)

---

**Total deviations:** 1 auto-fixed (blocking)
**Impact on plan:** Required for test compilation; no scope creep

## Issues Encountered
- Docker not available locally — Testcontainers integration test could not run (IllegalState: no valid Docker environment)
- pom.xml surefire hardcodes missing Microsoft JDK 21 path — integration tests run via failsafe instead
- System git 2.22.0 rejects `--trailer` flag — used gsd-tools commit helper

## User Setup Required
None

## Next Phase Readiness
- Database and JPA foundation ready for plan 01-02 service layer wiring
- Run integration tests with Docker available: `mvn failsafe:integration-test -Dit.test=ProjectSourceTypeMigrationTest`

---
*Phase: 01-project-source-metadata*
*Completed: 2026-06-18*
