# Pitfalls Research

**Domain:** CSV bulk import of LLM interaction telemetry into PostgreSQL via Spring Boot (brownfield extension of LLM Performance Analytics Platform)
**Researched:** 2026-06-17
**Confidence:** HIGH

## Critical Pitfalls

### Pitfall 1: Loading Entire CSV into Memory

**What goes wrong:**
A user uploads a 50–500 MB telemetry export. The backend reads the full file into a `byte[]` or `List<String>`, parses all rows into DTOs, then calls `InteractionService.ingest()` in one giant transaction. The JVM heap spikes, GC thrashes, and the request times out — or worse, OOM-kills the container while PostgreSQL holds row locks from a partial batch.

**Why it happens:**
CSV parsing tutorials default to `readAllBytes()` or `Files.readAllLines()`. Spring's `MultipartFile.getBytes()` is convenient but dangerous for bulk imports. Developers also mirror the single-row REST ingest path (`POST /api/interactions`) without recognizing that 10,000 rows × full hierarchy resolution is a different scale class.

**How to avoid:**
- Enforce a configurable max upload size (`spring.servlet.multipart.max-file-size`, reverse-proxy limit) aligned with expected telemetry volumes (e.g. 10–25 MB for MVP).
- Stream-parse with OpenCSV / Apache Commons CSV `CSVParser` over `InputStreamReader`, processing rows in chunks (e.g. 100–500 rows per sub-transaction).
- Reuse `InteractionService.ingest()` per row or small batch — do not fork parallel ingest logic.
- Return a summary envelope: `{ imported, skipped, errors: [{ row, field, message }] }` without holding all error objects for megabyte files.

**Warning signs:**
- Integration test only covers 5-row sample CSV.
- `MultipartFile` handler has no size guard before parsing.
- Single `@Transactional` wraps the entire import method.
- Heap metrics climb linearly with row count during load tests.

**Phase to address:**
Phase 2 (CSV import backend) — streaming parser, chunked transactions, upload size limits.

---

### Pitfall 2: CSV Encoding and BOM Corruption

**What goes wrong:**
Excel-exported CSVs arrive as UTF-16 LE or UTF-8 with BOM. The first column header parses as `\uFEFFproject_name` instead of `project_name`, causing "unknown column" errors for every row. Windows-1252 exports from legacy tools produce mojibake in `prompt` fields. Users blame the platform; support traces show silent column misalignment.

**Why it happens:**
Java defaults and many CSV libraries assume UTF-8 without BOM stripping. Excel on Windows saves CSV as system encoding unless the user explicitly chooses "CSV UTF-8". Telemetry exports from different teams use inconsistent encodings.

**How to avoid:**
- Document required encoding in sample CSV and upload UI: **UTF-8, no BOM preferred; UTF-8 with BOM accepted**.
- Strip BOM from first header cell before column mapping.
- Use `InputStreamReader` with explicit `StandardCharsets.UTF_8`; reject or transcode non-UTF-8 with a clear error rather than silent corruption.
- Normalize header names (trim, lowercase, snake_case) before matching to `CreateInteractionRequest` fields.

**Warning signs:**
- First-row validation fails with "missing required column project_name" on files that visibly contain it.
- Prompt text shows `Ã©` instead of `é` after import.
- Parser tests only use hand-crafted ASCII fixtures.

**Phase to address:**
Phase 2 (CSV import backend) — encoding detection, BOM handling, header normalization.

---

### Pitfall 3: Ambiguous and Locale-Sensitive Date Parsing

**What goes wrong:**
`started_at` values like `06/17/2026 14:30:00` parse as June 17 in US locale but as invalid or July 6 in EU context. ISO-8601 offsets (`2026-06-17T14:30:00+08:00`) are mishandled if parsed as `LocalDateTime` and stored without offset. Rows fail validation or — worse — land with wrong timestamps, corrupting latency calculations (`Duration.between(startedAt, endedAt)`) and dashboard timeline charts.

**Why it happens:**
`CreateInteractionRequest` uses `OffsetDateTime`; CSV is always strings. Developers reach for `DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")` without zone, or `SimpleDateFormat` with JVM default locale. External benchmark exports use mixed formats (epoch millis, `Z` suffix, space-separated).

**How to avoid:**
- Accept **one canonical format** in sample CSV: ISO-8601 with offset (`2026-06-17T14:30:00+00:00`).
- Parse with `OffsetDateTime.parse()` for ISO strings; document that bare local times are rejected.
- Optionally support epoch-millis as a documented alternate column — do not guess format per row.
- Validate `ended_at >= started_at` per row (already enforced in `InteractionService.ingest()`); surface row number in error message.
- Include both valid and invalid date rows in parser unit tests.

**Warning signs:**
- Parser uses `LocalDateTime` then calls `.atOffset(ZoneOffset.UTC)` for all rows.
- Tests pass on developer machine (US locale) but fail in CI (UTC).
- Latency aggregates show negative or zero values for imported data only.

**Phase to address:**
Phase 2 (CSV import backend) — strict date parsing contract, row-level validation messages.

---

### Pitfall 4: Duplicate Imports Without Idempotency

**What goes wrong:**
User uploads the same benchmark CSV twice (or clicks Upload twice during a slow response). The system creates duplicate `Interaction` rows under the same iteration because `findOrCreate` on hierarchy names is idempotent but **interaction inserts are always new**. Dashboard token totals double; comparison metrics skew; users cannot tell which import is authoritative.

**Why it happens:**
REST ingest (`POST /api/interactions`) is append-only by design — no natural dedup key in `CreateInteractionRequest`. CSV import reuses the same path. There is no `import_batch_id`, content hash, or external interaction ID column.

**How to avoid:**
- Define MVP behavior explicitly: **append-only with user warning**, or **reject file if identical project+experiment+iteration+timestamp+model tuple exists** (expensive), or **optional `external_id` column** for upsert (future).
- Return `imported` vs `duplicate_skipped` counts if dedup is implemented.
- Frontend: disable submit button during upload; show batch ID for support.
- Document in sample CSV README: re-uploading duplicates data.

**Warning signs:**
- No mention of idempotency in import API contract.
- `InteractionService.ingest()` always calls `interactionRepository.save()` without existence check.
- Users report "numbers don't match source export" after re-import.

**Phase to address:**
Phase 2 (CSV import backend) — idempotency policy documented and enforced; Phase 5 (verification) — re-upload integration test.

---

### Pitfall 5: Partial Failure — All-or-Nothing vs Per-Row Errors

**What goes wrong:**
Row 8,432 of 10,000 has `tokens_in = -1`. If the import runs in one transaction, the entire batch rolls back and the user gets a generic 500 with no row context. If each row is its own transaction with no batch summary, 9,999 rows commit and row 8,432 fails silently unless the user reads logs. Hierarchy can end up half-created if experiment validation fails mid-batch after projects were committed in separate transactions.

**Why it happens:**
Tension between `@Transactional` on `InteractionService.ingest()` (one row = one transaction is safe but slow) vs batch performance. The fragile find-or-create chain in `InteractionService` (see CONCERNS.md) makes cross-row transaction boundaries non-obvious.

**How to avoid:**
- Use **chunked transactions** (e.g. 100 rows): commit per chunk, collect errors, continue processing valid rows unless user opts for strict mode.
- Never swallow validation errors — return structured `rowErrors[]` with 1-based row numbers (accounting for header).
- Keep hierarchy resolution inside the same transaction as the interaction row for that ingest call (existing `InteractionService` behavior).
- Cap `errors` array in response (e.g. first 100) with `totalErrorCount` for large files.

**Warning signs:**
- Import endpoint returns only HTTP 200 or 500 with no per-row detail.
- Integration test asserts only happy-path 10-row file.
- Database shows projects/experiments without interactions after failed import.

**Phase to address:**
Phase 2 (CSV import backend) — chunked commit strategy, error aggregation; Phase 5 (verification) — partial-failure fixture tests.

---

### Pitfall 6: `source_type` Stored but Never Surfaced

**What goes wrong:**
CSV includes `source_type` values `mine` and `external`. Backend persists them on `Project` (or ignores them on CSV-only DTO). Comparison page project dropdown still calls `GET /api/projects` and lists all projects identically — users cannot distinguish their project from imported benchmarks. Worse: all rows marked `external` but comparison treats them as owned data; or `source_type` is written per-row instead of per-project, causing conflicting labels within one project name.

**Why it happens:**
`CreateInteractionRequest` has no `source_type` field today. Developers add CSV column parsing without extending the data model and API responses. Frontend `Comparison.tsx` maps `projects.data` to `{ label: p.name, value: p.id }` with no badge or filter. `ProjectResponse` DTO not updated.

**How to avoid:**
- Add `source_type` enum (`OWN`, `EXTERNAL`) on `Project` entity — set once at project creation during first row of import, not per interaction.
- Validate all rows in a file share the same `project_name` + `source_type` pair (or document multi-project files and set per project block).
- Extend `ProjectResponse` with `sourceType`; Comparison UI shows `[External] Benchmark GPT-4` vs `[Mine] My Agent`.
- Optional: filter/group dropdown by source type; allow selecting iterations from **different projects** (current UI only allows one project → one experiment — see Pitfall 7).

**Warning signs:**
- Flyway migration missing `source_type` column.
- CSV parser passes `source_type` to a DTO that `InteractionService.ingest()` ignores.
- Comparison page unchanged after backend "done".

**Phase to address:**
Phase 1 (data model & `source_type`) — schema + DTO; Phase 4 (cross-project comparison) — UI labels and selection UX.

---

### Pitfall 7: Comparison Page Single-Project Constraint Blocks Cross-Project Benchmarking

**What goes wrong:**
User imports their project (`mine`) and an external benchmark (`external`) as separate projects. Comparison page requires selecting **one project → one experiment → 2+ iterations**. User cannot compare their iteration against an external project's iteration in one view — the core value proposition fails even though data imported successfully.

**Why it happens:**
`Comparison.tsx` cascades `selectedProject` → `selectedExperiment` → `selectedIterationIds` within a single project tree. `ComparisonService` accepts iteration IDs (UUIDs) and can compare across projects at the API level, but the UI never loads iterations from two projects.

**How to avoid:**
- Phase 4 must extend Comparison UX: multi-project iteration picker, or "baseline project" + "candidate project" slots, or flat iteration search with `sourceType` badges.
- Verify `GET /api/comparison?iterationIds=...` works with IDs from different projects (backend likely already supports this).
- UAT scenario: import sample external CSV, select one `mine` iteration and one `external` iteration, charts render.

**Warning signs:**
- CSV import marked complete but no Comparison page changes in same milestone.
- UAT only tests two iterations within one imported file's project.
- Product owner reports "I don't see my benchmark."

**Phase to address:**
Phase 4 (cross-project comparison UI) — multi-project iteration selection.

---

### Pitfall 8: Name Normalization Collisions Across `source_type`

**What goes wrong:**
User's live project is named `Agent v2`. External benchmark CSV also uses project name `Agent v2` with `source_type=external`. `ProjectService.findOrCreate()` normalizes via `trim().replaceAll("\\s+", " ").toLowerCase()` and finds the existing **own** project. Benchmark data merges into the user's project; `source_type` on existing project is not updated; comparison is meaningless.

**Why it happens:**
`normalised_name` is globally unique on `projects` table. `source_type` is not part of the uniqueness key. Developers assume project name + source_type is a composite identity without changing upsert logic.

**How to avoid:**
- Option A: Composite unique key `(normalised_name, source_type)` — requires migration and `findOrCreate` signature change.
- Option B: Prefix external project names on import (`[External] Agent v2`) — UX friction but no schema change.
- Option C: Namespace in CSV (`project_name` + mandatory `source_type` → internal storage key `external:agent v2`).
- Document in sample CSV that external projects should use distinct names until composite key ships.

**Warning signs:**
- `findOrCreate` unchanged after `source_type` added.
- Integration test imports same name with different `source_type` and expects two projects — test not written.

**Phase to address:**
Phase 1 (data model) — uniqueness strategy; Phase 2 (import) — enforce at ingest.

---

### Pitfall 9: CSV Injection and Formula Injection

**What goes wrong:**
Malicious or careless CSV contains `=CMD|' /C calc'!A0` in `prompt` or `project_name`. When an admin opens an exported error report in Excel, formulas execute. Less critically, fields starting with `=`, `+`, `-`, `@` break Excel-based review workflows.

**Why it happens:**
Telemetry prompts contain arbitrary text including formula-like strings. Export/import round-trips through spreadsheet tools. Developers treat CSV as pure data, not as an attack surface against operators.

**How to avoid:**
- On **export** of error reports or sample downloads: prefix risky cell values with `'` or tab per OWASP CSV injection guidance.
- On **import**: store raw strings in PostgreSQL (no formula execution server-side); sanitize only in downloadable artifacts.
- Do not reflect unsanitized CSV cell values into HTML error modals without escaping (XSS if prompt contains `<script>`).

**Warning signs:**
- Error download is literal concatenation of failed row values into CSV without escaping.
- Frontend renders `row.error` with `dangerouslySetInnerHTML`.

**Phase to address:**
Phase 2 (backend) — export sanitization; Phase 3 (Dashboard upload UX) — safe error display.

---

### Pitfall 10: File Size Bomb and Decompression Attacks

**What goes wrong:**
Attacker uploads a `.csv` that is small on wire but expands to gigabytes of quoted fields with embedded newlines, causing parser memory blow-up. Or uploads zip/gzip-disguised file if content-type checks are loose. Single shared API key (see CONCERNS.md) means any key holder can DoS the instance.

**Why it happens:**
No `max-file-size`, no row-count limit, no per-request timeout. Multipart parsing completes before row validation. Demo security model treats all API key holders as trusted.

**How to avoid:**
- Hard limits: max file bytes, max rows (e.g. 50,000), max field length (match `@Size` on DTOs), max line length.
- Reject files with absurd quote-escape nesting early.
- Return `413 Payload Too Large` with clear message.
- Rate-limit import endpoint if moving beyond demo (out of scope but document).

**Warning signs:**
- Only Bean Validation on DTOs after full parse — too late.
- No timeout on import request in integration environment.

**Phase to address:**
Phase 2 (CSV import backend) — limits and early rejection; Phase 5 (verification) — load test with capped file.

---

### Pitfall 11: Parallel Ingest Logic Diverging from REST Path

**What goes wrong:**
CSV import implements its own hierarchy creation, cost calculation, or latency math instead of delegating to `InteractionService.ingest()`. REST-ingested rows and CSV-ingested rows differ subtly (missing tool calls, wrong `estimated_cost`, different normalization). PROJECT.md constraint explicitly forbids this.

**Why it happens:**
Perceived performance need to "bulk insert" bypasses service layer. Developer copies fields from `InteractionService` into a raw JDBC batch and drifts over time.

**How to avoid:**
- Single code path: CSV row → `CreateInteractionRequest` (+ `source_type` handled at project layer) → `ingest()`.
- If batch JDBC is added later, extract shared `buildInteraction()` used by both paths — do not duplicate in Phase 2.

**Warning signs:**
- New `CsvInteractionService` with `@Repository` saves and no call to `InteractionService`.
- CSV import integration test does not assert same response shape as `POST /api/interactions`.

**Phase to address:**
Phase 2 (CSV import backend) — code review gate; Phase 5 (verification) — parity test REST vs CSV row.

---

### Pitfall 12: `tools_called` and JSON Columns in CSV

**What goes wrong:**
CSV row includes `tools_called` as inline JSON or pipe-delimited string. Parser fails on escaped quotes, or silently drops tool calls. `response_metadata` Map field has same problem. Comparison `toolCallRate` shows 0 for all imported rows while REST-ingested rows show correct rates.

**Why it happens:**
`CreateInteractionRequest` expects structured `List<ToolCallRequest>` and `Map<String, Object>` — awkward in flat CSV. Sample CSV omits optional columns; users invent formats.

**How to avoid:**
- MVP: document `tools_called` as **optional empty** in sample CSV; defer complex nested JSON to future column or separate file.
- If supported: single JSON column with documented schema; validate with Jackson; row-level error on parse failure.
- Sample CSV demonstrates one row with tools, one without.

**Warning signs:**
- Parser uses manual string split for JSON.
- No test for tool call round-trip through CSV.

**Phase to address:**
Phase 2 (CSV import backend) — optional column contract; Phase 5 — sample CSV coverage.

---

## Technical Debt Patterns

Shortcuts that seem reasonable but create long-term problems.

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Parse entire file to memory | Faster to implement | OOM on large exports; never | Never for bulk import |
| Append-only import (no dedup) | Matches REST ingest semantics | Duplicate data on re-upload | MVP only — document clearly |
| `source_type` only in CSV, not DB | Skip migration | Comparison cannot filter; useless column | Never |
| Prefix `[External]` on names instead of composite key | No schema change | Ugly names; user confusion | Temporary until Phase 1 composite key |
| Single transaction for whole file | Atomic import story | All-or-nothing failure; lock contention | Never beyond ~100 rows |
| Skip encoding/BOM handling | Tests pass on dev fixtures | Production import failures from Excel | Never |
| Client-side only upload size check | Quick UI guard | Bypass via curl; server OOM | Never — mirror on server |

## Integration Gotchas

Common mistakes when connecting to external services.

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| PostgreSQL | One 10k-row transaction | Chunked commits; connection pool sized for concurrent dashboard + import |
| `InteractionService.ingest()` | Bypass for "speed" | Every CSV row flows through existing ingest; extend project creation for `source_type` |
| Flyway migration | Add `source_type` nullable, never backfill | Default existing projects to `OWN`; NOT NULL after backfill |
| React Dashboard upload | `fetch` without progress/timeout | Show progress, disable double-submit, display structured error list from API |
| `GET /api/projects` | Paginated list hides new imports | Ensure import refreshes query cache; default sort shows recent projects |
| Multipart upload (Spring) | Default 1 MB limit | Raise `max-file-size` intentionally with documented cap |
| Excel as CSV editor | Saves non-UTF-8 | Sample CSV + docs specify "CSV UTF-8"; BOM tolerance in parser |

## Performance Traps

Patterns that work at small scale but fail as usage grows.

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Per-row transaction, no batching | Import of 5k rows takes minutes | Chunk 100–500 rows; same transaction per chunk | >1k rows |
| N+1 hierarchy lookups per row | DB CPU spikes during import | `findOrCreate` already caches within transaction; avoid cross-chunk duplicate lookups via batch prefetch | >10k rows same project |
| Dashboard + import on same DB | Slow charts during upload | Acceptable for demo; document serial upload recommendation | Concurrent multi-GB imports |
| Loading all errors into response | Multi-MB JSON response | Cap error list; log full detail server-side | >100 validation failures |
| Synchronous import in HTTP request | Gateway timeout at 60s | Async job + poll status (future); or row cap for sync MVP | >~2k rows or slow disk |

## Security Mistakes

Domain-specific security issues beyond general web security.

| Mistake | Risk | Prevention |
|---------|------|------------|
| No server-side file size limit | DoS via API key; heap exhaustion | `max-file-size`, max rows, request timeout |
| CSV formula injection in error exports | Operator workstation compromise when opened in Excel | Prefix `=+-@` cells in downloadable error CSV |
| Unescaped error messages in UI | Stored XSS from malicious `prompt` field | Render errors as text; escape HTML |
| Shared API key on import endpoint | Anyone with demo key floods DB | Same as REST — document; separate admin key for sample-data (existing CONCERNS) |
| Trusting `Content-Type: text/csv` | Polyglot file attacks | Validate structure (header row, column count), not just MIME |
| Logging full CSV rows on error | PII/prompt leakage in logs | Log row number + field name only |

## UX Pitfalls

Common user experience mistakes in this domain.

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| "Upload successful" with zero rows imported | False confidence | Show `imported: 0`, `errors: N`, link to error detail |
| No sample CSV download | Format guesswork; support burden | Prominent "Download sample CSV" on Dashboard |
| Generic "Import failed" | Cannot fix CSV | Per-row errors with line numbers and column names |
| Comparison unchanged after import | Feature appears broken | Badge external projects; guide user to Comparison page post-import |
| Double-click upload | Duplicate data | Disable button; idempotency warning in success message |
| All projects named alike in dropdown | Cannot pick benchmark | Show `source_type` + interaction count in label |

## "Looks Done But Isn't" Checklist

Things that appear complete but are missing critical pieces.

- [ ] **CSV import endpoint:** Often missing row-level error response — verify 10-row file with 3 bad rows returns `imported: 7` and structured errors.
- [ ] **`source_type` column:** Often parsed but not persisted on `Project` — verify DB column and `ProjectResponse.sourceType`.
- [ ] **Comparison integration:** Often backend-only — verify user can select iterations from two different projects including an `EXTERNAL` one.
- [ ] **Encoding:** Often UTF-8-only without BOM strip — verify Excel "CSV UTF-8" file imports correctly.
- [ ] **Date fields:** Often locale-dependent — verify ISO-8601 offset strings round-trip to correct `latency_ms`.
- [ ] **Ingest parity:** Often divergent code path — verify CSV row produces same DB state as equivalent `POST /api/interactions`.
- [ ] **Re-upload:** Often duplicates silently — verify documented behavior and UI warning.
- [ ] **Sample CSV:** Often missing `source_type` examples — verify both `mine` and `external` rows in downloadable file.
- [ ] **Upload limits:** Often client-only — verify `curl` with oversized file gets 413 from server.
- [ ] **Name collision:** Often untested — verify same `project_name` with different `source_type` does not merge (per chosen strategy).

## Recovery Strategies

When pitfalls occur despite prevention, how to recover.

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Duplicate import | MEDIUM | Delete interactions by project ID or time range; add dedup before re-import |
| Wrong project merge (name collision) | HIGH | Manual DB split or delete erroneous interactions; fix uniqueness key; re-import |
| Partial import with bad state | MEDIUM | Transactional chunks leave valid rows — delete project subtree via admin API; re-import with fixed CSV |
| OOM during import | LOW | Restart service; lower chunk size; add limits; re-import smaller files |
| Corrupt timestamps | MEDIUM | SQL update if systematic offset; else delete affected interactions and re-import |
| Encoding garbled prompts | LOW | Accept data loss in prompts or delete and re-import with UTF-8 file |

## Pitfall-to-Phase Mapping

How roadmap phases should address these pitfalls. Phases are proposed for this milestone (no ROADMAP.md yet).

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| Memory / large file (P1) | Phase 2: CSV import backend | Load test 5k rows; heap stable; upload size 413 |
| Encoding / BOM (P2) | Phase 2: CSV import backend | Fixture: UTF-8 BOM Excel export imports |
| Date formats (P3) | Phase 2: CSV import backend | Unit tests: ISO offset, reject US date, reject `ended < started` |
| Duplicate imports (P4) | Phase 2 + Phase 5 | Re-upload test; docs state append-only |
| Partial failure (P5) | Phase 2: CSV import backend | Mixed valid/invalid file → partial commit + error list |
| `source_type` not surfaced (P6) | Phase 1: data model | `ProjectResponse` includes `sourceType`; DB NOT NULL |
| Comparison single-project (P7) | Phase 4: cross-project comparison UI | UAT: mine vs external iteration charts |
| Name collision (P8) | Phase 1: data model | Two projects same display name, different `source_type` |
| CSV injection (P9) | Phase 2 + Phase 3 | Error export opens safely in Excel |
| File size bomb (P10) | Phase 2: CSV import backend | Oversized file rejected; row cap enforced |
| Parallel ingest logic (P11) | Phase 2: CSV import backend | Code review: all paths call `InteractionService.ingest()` |
| JSON/tool columns (P12) | Phase 2 + Phase 5 | Sample CSV tool row matches REST ingest metrics |

### Proposed Phase Order (informed by pitfalls)

1. **Phase 1 — Data model & `source_type`:** Flyway migration, `Project.sourceType`, composite uniqueness decision, extend `ProjectResponse`.
2. **Phase 2 — CSV import backend:** Streaming parser, validation, chunked ingest via `InteractionService`, limits, error envelope, encoding/dates.
3. **Phase 3 — Dashboard upload UX:** Upload button, sample CSV download link, progress, structured feedback, safe error rendering.
4. **Phase 4 — Cross-project comparison UI:** Multi-project iteration selection, `source_type` badges in dropdowns.
5. **Phase 5 — Verification & sample assets:** Sample CSV (mine + external), integration tests (partial failure, re-upload, encoding, parity with REST).

## Sources

- `.planning/PROJECT.md` — requirements, constraints, `source_type` decision, ingest reuse mandate
- `.planning/codebase/CONCERNS.md` — hierarchy fragility, shared API key, normalization, scaling limits
- `.planning/codebase/ARCHITECTURE.md` — ingest flow, Comparison read path
- `CreateInteractionRequest.java` — field contract for CSV columns
- `InteractionService.java` — single-row ingest, timing validation, derived metrics
- `ProjectService.java` — `normalise()` and global unique `normalised_name`
- `Comparison.tsx` — single-project cascade selection (UI constraint)
- OWASP CSV Injection guidance — formula prefix on export
- Spring Boot multipart limits — `spring.servlet.multipart.*` configuration
- Brownfield CSV import post-mortem patterns (encoding, locale dates, memory) — common enterprise integration failures

---
*Pitfalls research for: CSV bulk import of LLM interaction telemetry into PostgreSQL via Spring Boot*
*Researched: 2026-06-17*
