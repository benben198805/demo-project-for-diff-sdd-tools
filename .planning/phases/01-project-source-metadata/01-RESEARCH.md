# Phase 1: Project Source Metadata - Research

**Researched:** 2026-06-18
**Domain:** Spring Boot 3.3 + JPA + Flyway schema evolution for project-level source labeling
**Confidence:** HIGH

<user_constraints>
## User Constraints (from PROJECT.md)

**CRITICAL:** No CONTEXT.md from `/gsd-discuss-phase` — locked decisions sourced from PROJECT.md Key Decisions and REQUIREMENTS.md.

### Locked Decisions
- **Full import, not ephemeral comparison data** — imported projects persist in PostgreSQL like API-ingested data
- **CSV `source_type` column for mine vs external** — column-based labeling over upload wizard or dual buttons (OUT OF SCOPE for Phase 1 implementation; schema must support it)
- **Reuse `InteractionService.ingest()`** — no parallel persistence path; `source_type` flows through `ProjectService` at find-or-create time
- **Extend existing Spring Boot + React stack** — no new runtime dependencies for Phase 1
- **API key auth unchanged** — `GET /api/projects` remains protected; no RBAC
- **Composite identity for same name + different source** — DATA-04 requires same `project_name` with different `source_type` must NOT merge (STATE.md: composite `(normalised_name, source_type)` uniqueness before first import)

### Claude's Discretion
- PostgreSQL `CHECK` constraint vs JPA-only enum validation for `source_type` values
- Whether `InteractionService.ingest()` gets an overload vs a new parameter on a package-private path
- Exact exception type when existing project `source_type` mismatches CSV row (e.g. `IllegalArgumentException` vs new domain exception)
- Frontend `api.ts` update in Phase 1 vs defer to Phase 5 (backend-only is sufficient for DATA-03)
- `POST /api/projects` body: add optional `sourceType` field or always default to `OWN`

### Deferred Ideas (OUT OF SCOPE)
- CSV parser, `ImportService`, `ImportController` — Phase 2–3
- Dashboard upload UI — Phase 4
- Comparison page badges and multi-project selection — Phase 5
- `source_type` filtering on project list (IMP-11) — v2
- `source_type` on `CreateInteractionRequest` — project-level metadata only; not per-interaction
- Name-prefix namespacing (Option C in PITFALLS.md) — rejected in favor of composite unique key
</user_constraints>

<architectural_responsibility_map>
## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| `source_type` column + composite unique index | Database/Storage | API/Backend (Flyway) | Uniqueness and backfill are DB concerns; Flyway owns schema evolution |
| `ProjectSourceType` enum + JPA mapping | API/Backend | — | Domain model lives in Spring service layer |
| `ProjectService.findOrCreate(name, desc, sourceType)` | API/Backend | — | Find-or-create is existing domain service responsibility |
| `ProjectResponse.sourceType` on `GET /api/projects` | API/Backend | Browser/Client (Phase 5) | DTO serialization in controller/service; frontend consumes later |
| `InteractionService.ingest()` source-type passthrough | API/Backend | — | Thin delegation to `ProjectService`; ingest remains single write path |
| CSV `source_type` column parsing | API/Backend | — | Deferred Phase 2; Phase 1 only prepares the service signature |
</architectural_responsibility_map>

<research_summary>
## Summary

Phase 1 adds a `source_type` discriminator to the `projects` table so own telemetry and external/benchmark imports can coexist under the same display name without incorrect merge. Today `projects.normalised_name` has a global unique index (`V1__init_schema.sql` line 12; `Project.java` line 28), and `ProjectService.findOrCreate` looks up by `normalised_name` only — a benchmark CSV row named "Agent v2" would attach to the user's existing "Agent v2" project.

The standard approach for brownfield Spring Boot + Flyway projects is a single additive migration (`V3__add_project_source_type.sql`) that: (1) adds the column with default `OWN`, (2) backfills existing rows, (3) drops the old unique index, (4) creates `UNIQUE (normalised_name, source_type)`. Java side: `ProjectSourceType` enum (`OWN`, `EXTERNAL`), `@Enumerated(STRING)` on `Project`, repository method `findByNormalisedNameAndSourceType`, and `ProjectService.findOrCreate` overload accepting `ProjectSourceType` defaulting to `OWN` for REST API ingest. `InteractionService.ingest()` gains a second overload (or optional parameter) so Phase 2 CSV import can pass source type without extending `CreateInteractionRequest`. `ProjectResponse` exposes `sourceType` as a string enum value for `GET /api/projects` and `GET /api/projects/{id}`.

**Primary recommendation:** Ship Flyway V3 with composite unique `(normalised_name, source_type)`, backfill existing projects as `OWN`, extend `ProjectService.findOrCreate(name, description, sourceType)` with `OWN` default, add `InteractionService.ingest(req, sourceType)` delegating to it, and expose `sourceType` on `ProjectResponse` — no changes to `CreateInteractionRequest` or frontend in this phase.
</research_summary>

<standard_stack>
## Standard Stack

Phase 1 uses only libraries already in `pom.xml` — no new dependencies.

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Spring Boot | 3.3.5 | Web, JPA, validation | Existing monolith stack |
| Flyway | 10.17.3 | Schema migration V3 | Already manages V1/V2; additive migration is idiomatic |
| Hibernate / Spring Data JPA | (Boot-managed) | `Project` entity + enum mapping | `@Enumerated(STRING)` is the standard JPA enum pattern |
| PostgreSQL | 16 (Docker/Testcontainers) | `CHECK`, `UNIQUE`, `DEFAULT` | Production DB; supports composite indexes |
| Lombok | 1.18.36 | Entity builders | Matches existing `Project` style |
| JUnit 5 + Mockito + Testcontainers | (Boot-managed) | Unit + integration tests | Existing test patterns in `ProjectServiceTest`, `IngestIntegrationTest` |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Jackson (via Spring) | (Boot-managed) | Serialize `sourceType` in JSON | Automatic on `ProjectResponse` record field |
| AssertJ | (Boot-managed) | Migration + service assertions | Integration test: two projects same name, different source |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Composite `(normalised_name, source_type)` unique index | Name-prefix namespacing (`external:agent v2` in DB) | Prefix hides real name in queries; composite key is cleaner for Comparison UX |
| PostgreSQL `CREATE TYPE ... AS ENUM` | `VARCHAR(20)` + `CHECK (source_type IN ('OWN','EXTERNAL'))` | PG enum harder to evolve; VARCHAR + CHECK or JPA-only validation is simpler for two values |
| Add `sourceType` to `CreateInteractionRequest` | Pass via `ingest(req, sourceType)` overload | Keeps API contract unchanged; `source_type` is project metadata not interaction field |
| `@Table(uniqueConstraints=...)` on entity | DB-only unique index in Flyway | Flyway is source of truth; drop JPA `unique=true` on `normalisedName` to avoid drift |

**Installation:**
```bash
# No new packages — Phase 1 is schema + Java only
mvn test -Dtest=ProjectServiceTest,IngestIntegrationTest
```
</standard_stack>

<architecture_patterns>
## Architecture Patterns

### System Architecture Diagram

```
POST /api/interactions (REST ingest)
    │
    ▼
InteractionService.ingest(req)
    │  sourceType = OWN (default)
    ▼
ProjectService.findOrCreate(name, desc, OWN)
    │  lookup: (normalised_name, OWN)
    ├─ found → return existing Project
    └─ not found → INSERT projects (name, normalised_name, source_type=OWN)
    ▼
ExperimentService.findOrCreate → IterationService.findOrCreate → persist Interaction


[Phase 2+] CSV row with source_type=external
    │
    ▼
InteractionService.ingest(req, EXTERNAL)    ← Phase 1 prepares this overload
    │
    ▼
ProjectService.findOrCreate(name, desc, EXTERNAL)
    │  lookup: (normalised_name, EXTERNAL)   ← separate row from OWN "Agent v2"
    ▼
(same hierarchy path)


GET /api/projects
    │
    ▼
ProjectService.findAll → ProjectResponse(..., sourceType)
    │
    ▼
JSON: { "sourceType": "OWN" | "EXTERNAL", ... }
```

### Recommended Project Structure

```
src/main/java/com/llmanalytics/
├── api/dto/
│   └── ProjectResponse.java              # + sourceType field
├── domain/
│   ├── model/
│   │   ├── Project.java                  # + sourceType; remove unique on normalisedName
│   │   └── ProjectSourceType.java        # NEW enum: OWN, EXTERNAL
│   ├── repository/
│   │   └── ProjectRepository.java        # + findByNormalisedNameAndSourceType
│   └── service/
│       ├── ProjectService.java           # findOrCreate(..., sourceType); create() composite check
│       └── InteractionService.java       # ingest(req, sourceType) overload
└── resources/db/migration/
    └── V3__add_project_source_type.sql   # NEW

src/test/java/com/llmanalytics/
├── service/ProjectServiceTest.java       # composite findOrCreate tests
└── integration/
    └── ProjectSourceTypeIntegrationTest.java  # NEW: same name, two source types
```

### Pattern 1: Additive Flyway Migration with Safe Backfill
**What:** Add nullable column with default, backfill, enforce NOT NULL, swap unique index.
**When to use:** Any brownfield column addition on a table with existing data and constraints.
**Example:**
```sql
-- V3__add_project_source_type.sql
ALTER TABLE projects
    ADD COLUMN source_type VARCHAR(20) NOT NULL DEFAULT 'OWN';

ALTER TABLE projects
    ADD CONSTRAINT chk_projects_source_type
    CHECK (source_type IN ('OWN', 'EXTERNAL'));

-- Existing rows already have DEFAULT 'OWN'; explicit backfill for clarity
UPDATE projects SET source_type = 'OWN' WHERE source_type IS NULL;

DROP INDEX IF EXISTS idx_projects_normalised_name;

CREATE UNIQUE INDEX idx_projects_normalised_name_source_type
    ON projects (normalised_name, source_type);
```

### Pattern 2: Composite Find-or-Create Key
**What:** Lookup and uniqueness use `(normalisedName, sourceType)` not `normalisedName` alone.
**When to use:** DATA-04 — same display name, different provenance.
**Example:**
```java
public enum ProjectSourceType { OWN, EXTERNAL }

public Project findOrCreate(String name, String description, ProjectSourceType sourceType) {
    String normalised = normalise(name);
    return projectRepository.findByNormalisedNameAndSourceType(normalised, sourceType)
        .orElseGet(() -> projectRepository.save(Project.builder()
            .name(name)
            .normalisedName(normalised)
            .description(description)
            .sourceType(sourceType)
            .build()));
}

// Backward-compatible delegate for REST ingest
public Project findOrCreate(String name, String description) {
    return findOrCreate(name, description, ProjectSourceType.OWN);
}
```

### Pattern 3: Ingest Overload Without DTO Change
**What:** `InteractionService` passes `sourceType` to `ProjectService` via overload; `CreateInteractionRequest` unchanged.
**When to use:** PROJECT.md constraint — reuse ingest path; `source_type` is not an interaction field.
**Example:**
```java
public InteractionDetailResponse ingest(CreateInteractionRequest req) {
    return ingest(req, ProjectSourceType.OWN);
}

public InteractionDetailResponse ingest(CreateInteractionRequest req, ProjectSourceType sourceType) {
    Project project = projectService.findOrCreate(
        req.projectName(), req.projectDescription(), sourceType);
    // ... remainder unchanged
}
```

### Pattern 4: Source-Type Mismatch Guard (for Phase 2 CSV)
**What:** When project exists, verify requested `sourceType` matches stored value; do not overwrite.
**When to use:** Re-import or mixed rows for same `project_name` with conflicting `source_type`.
**Example:**
```java
public Project findOrCreate(String name, String description, ProjectSourceType sourceType) {
    String normalised = normalise(name);
    return projectRepository.findByNormalisedNameAndSourceType(normalised, sourceType)
        .orElseGet(() -> {
            // Optional: if ANY project exists with same normalised_name but different sourceType,
            // composite key allows both — no conflict. Only fail if same composite key exists
            // with different description semantics (not needed for uniqueness).
            return projectRepository.save(/* ... */);
        });
}
```
Note: With composite unique key, `findByNormalisedNameAndSourceType` is sufficient. A row importing `external` for name "X" will never return the `OWN` project for "X". Mismatch errors occur only if Phase 2 adds validation that all rows for a `project_name` share one `source_type` within a file.

### Anti-Patterns to Avoid
- **Global `normalised_name` uniqueness after adding `source_type`:** Defeats DATA-04; benchmark data merges into own project
- **Storing `source_type` on `interactions`:** Redundant; comparison is project-scoped
- **Updating `source_type` on existing project:** Would relabel API-ingested data; set only at creation
- **Skipping backfill before NOT NULL:** Existing demo/seed projects must default to `OWN`
</architecture_patterns>

<dont_hand_roll>
## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Schema versioning | Manual SQL in prod | Flyway V3 migration | Repeatable, tested, matches V1/V2 pattern |
| Enum persistence | String column + manual validation only | `@Enumerated(EnumType.STRING)` + DB `CHECK` | Type safety in Java; DB guard against bad inserts |
| Unique constraint migration | Application-only dedup | `DROP INDEX` + `CREATE UNIQUE INDEX` in Flyway | Race conditions under concurrent ingest bypass app checks |
| JSON field for `sourceType` | `"sourceType": { "kind": "own" }` | Flat enum string `"OWN"` | Matches existing DTO records; simple frontend badge in Phase 5 |
| Custom normalisation per source type | Different normalise rules for EXTERNAL | Same `ProjectService.normalise()` | Display name stays user-facing; composite key handles collision |

**Key insight:** The hard part is the uniqueness migration, not the enum. Flyway must drop the old index before composite inserts succeed. Do not rely on JPA `unique=true` alone — it currently mirrors the old global constraint and must be removed from `Project.java`.
</dont_hand_roll>

<common_pitfalls>
## Common Pitfalls

### Pitfall 1: Forgetting to Drop Old Unique Index
**What goes wrong:** Migration adds `source_type` but leaves `idx_projects_normalised_name`; inserting "Agent v2" EXTERNAL fails with duplicate key even though OWN row exists.
**Why it happens:** Additive migrations often only `ADD COLUMN`; developers miss index swap.
**How to avoid:** V3 must `DROP INDEX idx_projects_normalised_name` then create composite index.
**Warning signs:** Integration test `sameNameDifferentSourceType_createsTwoProjects` fails with `DataIntegrityViolationException`.

### Pitfall 2: JPA Entity Still Declares `unique=true` on `normalisedName`
**What goes wrong:** Hibernate schema validation (if enabled) or duplicate annotation confuses maintainers; tests may not catch prod Flyway-only deploy.
**Why it happens:** `Project.java` line 28 has `unique = true` on `normalisedName`.
**How to avoid:** Remove column-level `unique`; optionally add `@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"normalisedName", "sourceType"}))` aligned with DB.
**Warning signs:** Entity annotation contradicts V3 SQL.

### Pitfall 3: `create()` Still Checks Global Name Uniqueness
**What goes wrong:** `POST /api/projects` with name matching an EXTERNAL project throws 409 incorrectly, or allows duplicate OWN names.
**Why it happens:** `ProjectService.create()` uses `findByNormalisedName` only (line 49).
**How to avoid:** Change `create()` to check `findByNormalisedNameAndSourceType(normalised, OWN)` — REST-created projects are always `OWN`.
**Warning signs:** User can create two OWN projects with same normalised name after migration if check is removed entirely — check must be composite with `OWN`.

### Pitfall 4: `ProjectResponse` Constructor Call Sites Break
**What goes wrong:** Compile errors in `ProjectService.toResponse`, tests, mocks.
**Why it happens:** Java record adds required field `sourceType`.
**How to avoid:** Grep all `new ProjectResponse(` usages; update `ProjectControllerTest` mock responses.
**Warning signs:** `mvn compile` fails in test sources.

### Pitfall 5: InteractionService Tests Mock Old `findOrCreate` Signature
**What goes wrong:** Mockito `when(projectService.findOrCreate(anyString(), any()))` still works for 2-arg overload but misses coverage for source-type path.
**Why it happens:** Four test methods in `InteractionServiceTest` stub 2-arg method only.
**How to avoid:** Keep 2-arg delegate; add one test for `ingest(req, EXTERNAL)` verifying 3-arg call.
**Warning signs:** Phase 2 CSV import works in prod but was never unit-tested at ingest boundary.

### Pitfall 6: Existing Projects Not Backfilled to OWN
**What goes wrong:** NULL `source_type` on legacy rows; NOT NULL constraint fails or comparison logic breaks.
**Why it happens:** DEFAULT handles new inserts but explicit `UPDATE` documents intent for seeded data.
**How to avoid:** `DEFAULT 'OWN'` on `ADD COLUMN` plus explicit `UPDATE` in V3.
**Warning signs:** `GET /api/projects` returns null `sourceType` for demo data.
</common_pitfalls>

<code_examples>
## Code Examples

### Flyway V3 Migration (full)
```sql
-- Source: Flyway additive migration pattern; aligned with V1__init_schema.sql
ALTER TABLE projects
    ADD COLUMN source_type VARCHAR(20) NOT NULL DEFAULT 'OWN';

ALTER TABLE projects
    ADD CONSTRAINT chk_projects_source_type
    CHECK (source_type IN ('OWN', 'EXTERNAL'));

UPDATE projects SET source_type = 'OWN';

DROP INDEX IF EXISTS idx_projects_normalised_name;

CREATE UNIQUE INDEX idx_projects_normalised_name_source_type
    ON projects (normalised_name, source_type);
```

### Project Entity Enum Mapping
```java
// Source: Spring Data JPA enum mapping standard
@Entity
@Table(name = "projects")
public class Project {
    // ...
    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    @Builder.Default
    private ProjectSourceType sourceType = ProjectSourceType.OWN;
}
```

### Repository Method
```java
// Source: Spring Data JPA derived query convention
Optional<Project> findByNormalisedNameAndSourceType(
    String normalisedName, ProjectSourceType sourceType);
```

### ProjectResponse with sourceType
```java
// Source: existing record style in api/dto/ProjectResponse.java
public record ProjectResponse(
    UUID id,
    String name,
    String description,
    OffsetDateTime createdAt,
    long experimentCount,
    long interactionCount,
    ProjectSourceType sourceType   // serializes as "OWN" or "EXTERNAL"
) {}
```

### Integration Test Sketch
```java
// Source: IngestIntegrationTest Testcontainers pattern
@Test
void sameDisplayName_differentSourceType_createsSeparateProjects() throws Exception {
    // Ingest row 1 → OWN project "Benchmark Agent"
    interactionService.ingest(req, ProjectSourceType.OWN);
    // Ingest row 2 → EXTERNAL project "Benchmark Agent" (same name)
    interactionService.ingest(req, ProjectSourceType.EXTERNAL);

    mockMvc.perform(get("/api/projects").header("X-API-Key", API_KEY))
        .andExpect(jsonPath("$.data.content.length()").value(2))
        .andExpect(jsonPath("$.data.content[?(@.name=='Benchmark Agent')].sourceType")
            .value(containsInAnyOrder("OWN", "EXTERNAL")));
}
```
</code_examples>

<sota_updates>
## State of the Art (2024-2025)

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Global unique project name | Composite (name, source_type) | This milestone | Required for cross-project benchmark import |
| Single `findOrCreate(name)` | `findOrCreate(name, desc, sourceType)` | Phase 1 | All ingest callers must pass or default `OWN` |
| `ProjectResponse` without provenance | `sourceType` on list/detail | Phase 1 | Enables Phase 5 Comparison badges without new endpoint |

**New tools/patterns to consider:**
- **Testcontainers Flyway verify:** Run integration tests against real V1→V3 migration chain (already used in `IngestIntegrationTest`)

**Deprecated/outdated:**
- **`findByNormalisedName` as sole lookup:** Replace with `findByNormalisedNameAndSourceType` in find-or-create; keep old method only if needed for migration scripts (prefer deprecating)
</sota_updates>

<open_questions>
## Open Questions

1. **Should `POST /api/projects` accept optional `sourceType`?**
   - What we know: REQUIREMENTS focus on CSV for EXTERNAL; REST ingest defaults OWN
   - What's unclear: Whether users manually create EXTERNAL projects via API
   - Recommendation: Default `create()` to `OWN` only; defer optional `sourceType` on `CreateProjectRequest` unless discuss-phase requests it

2. **Deprecate `findByNormalisedName` repository method?**
   - What we know: Only `ProjectService` uses it today
   - What's unclear: Sample data seeder or other callers
   - Recommendation: Replace usages with composite method; remove or mark `@Deprecated` to prevent regression

3. **Frontend `api.ts` in Phase 1?**
   - What we know: DATA-03 is backend exposure; Phase 5 does Comparison UX
   - What's unclear: Whether OpenAPI/codegen must stay in sync
   - Recommendation: Update `frontend/src/types/api.ts` `ProjectResponse` with optional `sourceType?: 'OWN' | 'EXTERNAL'` in same PR for contract parity (low cost)
</open_questions>

## File Change List

| File | Action | Purpose |
|------|--------|---------|
| `src/main/resources/db/migration/V3__add_project_source_type.sql` | **CREATE** | Add column, CHECK, backfill, swap unique index |
| `src/main/java/com/llmanalytics/domain/model/ProjectSourceType.java` | **CREATE** | `OWN`, `EXTERNAL` enum |
| `src/main/java/com/llmanalytics/domain/model/Project.java` | **MODIFY** | Add `sourceType`; remove `unique=true` on `normalisedName` |
| `src/main/java/com/llmanalytics/domain/repository/ProjectRepository.java` | **MODIFY** | Add `findByNormalisedNameAndSourceType` |
| `src/main/java/com/llmanalytics/domain/service/ProjectService.java` | **MODIFY** | `findOrCreate(..., sourceType)`; update `create()` composite check; `toResponse` includes sourceType |
| `src/main/java/com/llmanalytics/domain/service/InteractionService.java` | **MODIFY** | `ingest(req, sourceType)` overload; default `ingest(req)` → OWN |
| `src/main/java/com/llmanalytics/api/dto/ProjectResponse.java` | **MODIFY** | Add `sourceType` field |
| `src/test/java/com/llmanalytics/service/ProjectServiceTest.java` | **MODIFY** | Tests for 3-arg findOrCreate, composite create duplicate |
| `src/test/java/com/llmanalytics/service/InteractionServiceTest.java` | **MODIFY** | Test ingest with EXTERNAL passes source type |
| `src/test/java/com/llmanalytics/api/ProjectControllerTest.java` | **MODIFY** | Update `ProjectResponse` constructor in mocks |
| `src/test/java/com/llmanalytics/integration/ProjectSourceTypeIntegrationTest.java` | **CREATE** | Testcontainers: migration, two projects same name, API returns sourceType |
| `frontend/src/types/api.ts` | **MODIFY** (optional) | Add `sourceType` to `ProjectResponse` interface |

**Out of scope for Phase 1 (later phases):**
- `CreateInteractionRequest` — no `source_type` field
- `ImportService`, `CsvParser`, `ImportController`
- `Comparison.tsx`, `ProjectSelector.tsx` badges
- `contracts/openapi.yaml` — update when API contract formally versioned

<sources>
## Sources

### Primary (HIGH confidence)
- `.planning/PROJECT.md` — constraints, ingest reuse, `source_type` column decision
- `.planning/REQUIREMENTS.md` — DATA-01 through DATA-04 acceptance criteria
- `.planning/research/ARCHITECTURE.md` — Phase 1 scope, composite uniqueness, ingest adapter pattern
- `.planning/research/PITFALLS.md` — Pitfall 6 (not surfaced), Pitfall 8 (name collision)
- `src/main/resources/db/migration/V1__init_schema.sql` — current `idx_projects_normalised_name`
- `src/main/java/com/llmanalytics/domain/model/Project.java` — entity baseline
- `src/main/java/com/llmanalytics/domain/service/ProjectService.java` — `findOrCreate`, `create`, `normalise`
- `src/main/java/com/llmanalytics/domain/service/InteractionService.java` — ingest call chain line 58

### Secondary (MEDIUM confidence)
- `.planning/ROADMAP.md` — Phase 1 plans 01-01 through 01-03, success criteria
- `.planning/STATE.md` — composite uniqueness decision note
- `src/test/java/com/llmanalytics/integration/IngestIntegrationTest.java` — Testcontainers migration test pattern

### Tertiary (LOW confidence — validate during implementation)
- Hibernate `@Builder.Default` on enum field with Lombok — verify builder sets `sourceType` correctly in tests
</sources>

<metadata>
## Metadata

**Research scope:**
- Core technology: Flyway schema migration, JPA enum, Spring Data derived queries
- Ecosystem: Existing Spring Boot 3.3.5 stack only
- Patterns: Composite find-or-create, ingest overload, DTO exposure
- Pitfalls: Index swap, JPA unique drift, create() duplicate logic, test updates

**Confidence breakdown:**
- Standard stack: HIGH — no new libraries; established project patterns
- Architecture: HIGH — aligned with ARCHITECTURE.md and brownfield code inspection
- Pitfalls: HIGH — PITFALLS.md Pitfall 8 directly addresses this phase
- Code examples: HIGH — derived from actual `V1` schema and service signatures

**Research date:** 2026-06-18
**Valid until:** 2026-07-18 (30 days — stable Spring/Flyway patterns)
</metadata>

---

## RESEARCH COMPLETE

**Primary recommendation:** Add Flyway `V3__add_project_source_type.sql` that backfills existing projects as `OWN`, drops the global `normalised_name` unique index, and creates `UNIQUE (normalised_name, source_type)`; extend `ProjectService.findOrCreate(name, description, sourceType)` and `InteractionService.ingest(req, sourceType)` with `OWN` as the default for REST API; expose `sourceType` on `ProjectResponse` for `GET /api/projects`.

*Phase: 01-project-source-metadata*
*Research completed: 2026-06-18*
*Ready for planning: yes*
