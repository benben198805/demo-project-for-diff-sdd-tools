# Stack Research

**Domain:** CSV bulk import for LLM interaction telemetry (brownfield Spring Boot 3.3 + React 18)
**Researched:** 2026-06-17
**Confidence:** HIGH

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| Spring Boot Web (existing) | 3.3.5 | `MultipartFile` upload endpoint | Already on classpath via `spring-boot-starter-web`; Servlet 3.0 multipart is auto-configured — no new starter |
| Apache Commons CSV | 1.14.1 | Server-side CSV parsing | Header-based column access, RFC 4180 presets, streaming `CSVParser` iterator; maps cleanly to `CreateInteractionRequest` + Jakarta Validation without annotation magic |
| Spring `@Transactional` + `InteractionService.ingest()` (existing) | — | Row persistence | PROJECT.md requires reusing ingest path — one library call per valid row, no parallel schema or batch framework |
| Ant Design `Upload` (existing) | 5.21.x | Dashboard file picker + progress UI | Already in frontend stack; `accept=".csv"`, `beforeUpload` guards, `customRequest` for API-key multipart POST |
| Axios `FormData` (existing) | 1.7.7 | Multipart HTTP transport | Upload calls must **omit** default `Content-Type: application/json` so browser sets `multipart/form-data` boundary |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `spring.servlet.multipart.*` (Boot config) | Boot 3.3.5 defaults | File size limits, temp storage | Raise `max-file-size` / `max-request-size` above 1 MB / 10 MB defaults for benchmark CSVs |
| Jakarta Bean Validation (existing) | via `spring-boot-starter-validation` | Per-row field validation | Validate mapped `CreateInteractionRequest` (or intermediate row DTO) before calling `ingest()` |
| Jackson `ObjectMapper` (existing) | Boot-managed | `response_metadata`, `tools_called` JSON columns | Parse optional JSON string cells in CSV after Commons CSV extracts raw strings |
| `java.time.OffsetDateTime` (JDK 21) | — | Timestamp parsing | Parse ISO-8601 `started_at` / `ended_at` cells; reject row on `DateTimeParseException` |
| `MockMultipartFile` (test) | via `spring-boot-starter-test` | Controller/integration tests | Upload fixture CSVs in `@WebMvcTest` and Testcontainers integration tests |
| Ant Design `message` / `Alert` / `Table` (existing) | 5.21.x | Upload feedback UI | Show success count + per-row validation errors returned by import endpoint |
| React Query `useMutation` (existing) | 5.59.x | Upload state + cache invalidation | Invalidate dashboard/comparison queries after successful import |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| Maven dependency (one line) | Add Commons CSV | Only new runtime dependency justified for this feature |
| `application.yml` multipart block | Tune upload limits | Start with `10MB` file/request; telemetry CSVs are row-heavy, not column-heavy |
| Vitest + Testing Library | Frontend upload component tests | Mock `customRequest`; assert `FormData` contains `file` part |
| SpotBugs / Checkstyle (existing) | Static analysis | No change — new import service follows existing package layout |

## Installation

```bash
# Backend — add to pom.xml <dependencies>
# (only new runtime dependency for CSV import)

# <dependency>
#   <groupId>org.apache.commons</groupId>
#   <artifactId>commons-csv</artifactId>
#   <version>1.14.1</version>
# </dependency>

# application.yml — raise Spring Boot multipart defaults
# spring:
#   servlet:
#     multipart:
#       max-file-size: 10MB
#       max-request-size: 10MB

# Frontend — no new npm packages
# Use antd Upload + existing axios; add upload helper that posts FormData
```

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| Apache Commons CSV 1.14.1 | OpenCSV 5.12.0 | Prefer OpenCSV if team wants `@CsvBindByName` bean binding and is willing to accept extra transitive deps (`commons-lang3`, `commons-text`, `commons-beanutils`) |
| Server-side parse + single multipart POST | Client-side parse (Papa Parse) + N× `POST /api/interactions` | Never for this feature — duplicates validation, slow for thousands of rows, poor atomic error reporting |
| `InteractionService.ingest()` per row | Spring Batch `FlatFileItemReader` | Only if imports regularly exceed ~50k rows **and** need restartable jobs, scheduling, or chunk audit tables |
| Ant Design `Upload` | Raw `<input type="file">` | Only for minimal prototype; Upload gives progress, drag-drop, and consistent Ant Design UX on Dashboard |
| Commons CSV `CSVPrinter` for sample download | Hand-written CSV string | Either works; `CSVPrinter` avoids escaping bugs in sample file generator |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| **Spring Batch** (`spring-boot-starter-batch`) | Heavy operational model (JobRepository, steps, restart metadata) for a Dashboard button upload; conflicts with “extend existing stack” constraint | Commons CSV streaming in a `@Service`, optional chunk commits inside one request |
| **Jackson `jackson-dataformat-csv`** | Weaker handling of messy real-world CSV (Excel exports, embedded commas); awkward fit with existing `CreateInteractionRequest` record + Jakarta Validation pipeline | Apache Commons CSV for parsing → manual map → `Validator.validate()` |
| **Papa Parse** (frontend) | Splits validation between browser and server; large files block main thread; contradicts single source of truth for column contract | Server parses authoritative copy; frontend only sends file bytes |
| **Base64-in-JSON upload** | Inflates payload ~33%, breaks existing JSON API patterns, still needs server decode | Standard `multipart/form-data` via `MultipartFile` |
| **PostgreSQL `COPY FROM`** | Requires staging table + column layout matching DB, bypasses `InteractionService` business logic (hierarchy creation, cost calc, tool calls) | `ingest()` per row (or batched flush every N rows within same service) |
| **SuperCSV / uniVocity-parsers** | Smaller community, less Spring-ecosystem documentation, no advantage for simple header CSV | Apache Commons CSV |
| **Manual `String.split(",")`** | Breaks on quoted fields, multiline prompts, escaped commas in `prompt` column | RFC 4180–aware parser |
| **New auth mechanism for upload** | PROJECT.md: same API key as `/api/**` | Reuse `X-API-Key` on multipart request (axios header or `Upload` `headers` prop) |

## Stack Patterns by Variant

**Default (recommended) — Dashboard upload, hundreds to low thousands of rows:**
- Endpoint: `POST /api/interactions/import` with `consumes = MULTIPART_FORM_DATA`, `@RequestParam("file") MultipartFile file`
- Parse with `CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setIgnoreEmptyLines(true).build()`
- Map each `CSVRecord` → row DTO → `CreateInteractionRequest` (include `source_type` for project labeling)
- Collect row errors (line number + message); ingest valid rows; return `{ importedCount, skippedCount, errors[] }`
- Frontend: `Upload` with `maxCount={1}`, `accept=".csv,text/csv"`, `customRequest` posting `FormData`

**If `source_type` column present (`mine` | `external`):**
- Map to new `Project.sourceType` (or equivalent) via Flyway migration — not a CSV-library concern
- Validate enum values during row mapping before `ingest()`; reject unknown values per row

**If optional JSON columns (`response_metadata`, `tools_called`):**
- Keep as CSV string cells; `ObjectMapper.readValue()` in mapper layer
- On `JsonProcessingException`, record row error — do not fail entire file silently

**If file exceeds multipart limit:**
- Return `413` with clear message; document max size on Dashboard near Upload button
- Do not add chunked/resumable upload (out of scope for benchmark CSV use case)

**If duplicate project names across source types:**
- Resolve in `ProjectService.findOrCreate()` using `(normalisedName, sourceType)` — domain change, not parser change

**Sample CSV download:**
- `GET /api/interactions/import/sample` returning `text/csv` attachment
- Generate with Commons CSV `CSVPrinter` using same header row as import parser expects

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| `commons-csv@1.14.1` | Java 21 | Requires Java 8+; no JPMS friction on classpath |
| `commons-csv@1.14.1` | Spring Boot 3.3.5 | Pure utility JAR; no Spring version coupling |
| `spring-boot-starter-web@3.3.5` | `MultipartFile` (Spring Web) | Multipart auto-config enabled by default (`spring.servlet.multipart.enabled=true`) |
| Default `max-file-size` 1 MB | Telemetry CSVs | **Must override** — a few thousand prompt-heavy rows can exceed 1 MB |
| `antd@5.21` | React 18.3 | `Upload` API stable; uses `rc-upload@~4.11` transitively (already in lockfile) |
| `axios@1.7.7` | `FormData` upload | Create per-request config without `Content-Type` header for multipart |
| OpenCSV 5.12.0 (alt) | Java 21 | Multi-release JAR; pulls 4+ transitive Apache Commons libs — acceptable but heavier than Commons CSV alone |

## Architecture Sketch

```
Dashboard (antd Upload)
    │  multipart/form-data + X-API-Key
    ▼
InteractionImportController
    │  MultipartFile.getInputStream()
    ▼
CsvInteractionImportService
    │  Commons CSV parse (streaming)
    │  map row → CreateInteractionRequest
    │  Validator.validate()
    ▼
InteractionService.ingest()  ← existing path per valid row
    ▼
PostgreSQL (projects → experiments → iterations → interactions)
```

## Prescriptive Choices Summary

1. **Add exactly one dependency:** `org.apache.commons:commons-csv:1.14.1`
2. **Add zero frontend dependencies** — Ant Design Upload + Axios FormData
3. **Configure multipart limits** in `application.yml` (10 MB starting point)
4. **Do not add Spring Batch, Papa Parse, or Jackson CSV**
5. **Reuse** `InteractionService.ingest()`, Jakarta Validation, API key filter, React Query mutation patterns

## Sources

- [Apache Commons CSV 1.14.1 release](https://commons.apache.org/proper/commons-csv/changes.html) — latest stable version, Java 8+ (HIGH)
- [Maven Central `commons-csv:1.14.1`](https://repo.maven.apache.org/maven2/org/apache/commons/commons-csv/1.14.1/) — artifact availability (HIGH)
- [Maven Central `opencsv:5.12.0`](https://central.sonatype.com/artifact/com.opencsv/opencsv/5.12.0) — alternative version verified (HIGH)
- [Spring Boot 3.3 `MultipartProperties`](https://docs.enterprise.spring.io/spring-boot/3.3/api/java/org/springframework/boot/autoconfigure/web/servlet/MultipartProperties.html) — default 1 MB / 10 MB limits (HIGH)
- [Spring guide: uploading files](https://github.com/spring-guides/gs-uploading-files/blob/main/README.adoc) — `MultipartFile` + Boot auto-config (HIGH)
- [Ant Design Upload](https://ant.design/components/upload) — `customRequest`, `accept`, progress (HIGH)
- Project `pom.xml`, `.planning/codebase/STACK.md`, `CreateInteractionRequest.java` — brownfield baseline (HIGH)
- Community comparisons (Commons CSV vs OpenCSV vs Batch) — pattern guidance for scale thresholds (MEDIUM)

---
*Stack research for: CSV bulk import — LLM Performance Analytics (brownfield extension)*
*Researched: 2026-06-17*
