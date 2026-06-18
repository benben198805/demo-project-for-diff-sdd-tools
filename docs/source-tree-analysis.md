# Source Tree Analysis

**Project:** spec-kit-spring-react-demo  
**Repository Type:** Multi-part monorepo (embedded SPA)  
**Last Updated:** 2026-06-18

## Annotated Directory Tree

```
spec-kit-spring-react-demo/
├── src/                              # ★ Backend source (Java)
│   ├── main/
│   │   ├── java/com/llmanalytics/
│   │   │   ├── LlmAnalyticsApplication.java    # ★ App entry point
│   │   │   ├── api/                            # REST layer
│   │   │   │   ├── controller/                 # 7 controllers
│   │   │   │   ├── dto/                        # Request/response DTOs
│   │   │   │   ├── GlobalExceptionHandler.java
│   │   │   │   └── SuccessEnvelope.java
│   │   │   ├── config/                         # Security + SPA fallback
│   │   │   ├── domain/
│   │   │   │   ├── model/                      # 6 JPA entities
│   │   │   │   ├── repository/                 # 6 Spring Data repos
│   │   │   │   └── service/                    # 7 domain services
│   │   │   └── infra/
│   │   │       ├── persistence/                # Gzip converter
│   │   │       └── seed/                       # Sample data loader
│   │   └── resources/
│   │       ├── application.yml                 # ★ Default config
│   │       ├── application-docker.yml          # Docker profile
│   │       └── db/migration/                   # ★ Flyway SQL migrations
│   └── test/java/com/llmanalytics/             # Unit + integration tests
│       ├── api/                                  # Controller tests (MockMvc)
│       ├── service/                              # Service unit tests
│       └── integration/                          # Testcontainers tests
│
├── frontend/                         # ★ React SPA source
│   ├── src/
│   │   ├── main.tsx                  # ★ Frontend entry
│   │   ├── App.tsx                   # Router setup
│   │   ├── components/               # Shared UI + charts
│   │   ├── context/                  # ProjectContext
│   │   ├── hooks/                    # React Query hooks
│   │   ├── pages/                    # Route pages (3)
│   │   ├── services/                 # API client + services
│   │   └── types/                    # TypeScript types
│   ├── package.json                  # ★ Frontend dependencies
│   ├── vite.config.ts                # Build + dev proxy config
│   └── vitest.config.ts              # Test config
│
├── specs/                            # ★ spec-kit artifacts (original requirements)
│   └── 001-llm-perf-analytics/
│       ├── spec.md                   # Feature specification
│       ├── plan.md                   # Technical plan + Q&A
│       ├── tasks.md                  # Implementation task list
│       ├── research.md               # Research notes
│       └── contracts/openapi.yaml    # OpenAPI contract
│
├── .specify/                         # spec-kit configuration
│   └── memory/constitution.md        # Project principles
│
├── _bmad/                            # BMad Method installation
│   ├── bmm/config.yaml               # Module config
│   └── _config/                      # Skill catalog, manifest
│
├── docs/                             # ★ Generated project knowledge (this folder)
│
├── k6/                               # Load test scripts
│   └── ingest-load-test.js
│
├── pom.xml                           # ★ Maven build (backend + frontend embed)
├── Dockerfile                        # ★ Multi-stage production build
├── docker-compose.yml                # ★ Local full-stack deployment
├── checkstyle.xml                    # Java code style
└── README.md                         # spec-kit demo walkthrough
```

## Critical Directories

| Directory | Purpose | Part |
|-----------|---------|------|
| `src/main/java/.../api/controller/` | REST API endpoints | backend |
| `src/main/java/.../domain/service/` | Business logic | backend |
| `src/main/java/.../domain/model/` | JPA entities | backend |
| `src/main/resources/db/migration/` | Database schema | backend |
| `frontend/src/pages/` | UI route pages | frontend |
| `frontend/src/services/` | API integration | frontend |
| `frontend/src/components/charts/` | Visualization | frontend |
| `specs/001-llm-perf-analytics/` | Original requirements | docs |
| `docs/` | BMad brownfield documentation | docs |

## Entry Points

| Entry | File | Description |
|-------|------|-------------|
| Backend bootstrap | `LlmAnalyticsApplication.java` | Spring Boot main |
| Frontend bootstrap | `frontend/src/main.tsx` | React render |
| API routes | `api/controller/*.java` | REST handlers |
| SPA routes | `frontend/src/App.tsx` | React Router |
| DB schema | `db/migration/V1__init_schema.sql` | Flyway init |
| Docker runtime | `Dockerfile` stage 3 | JRE + JAR |

## Integration Points

| From | To | Mechanism |
|------|----|-----------|
| frontend services | backend controllers | HTTP REST `/api/*` |
| Maven build | frontend dist | `frontend-maven-plugin` + resource copy |
| Spring Boot | PostgreSQL | JDBC via HikariCP |
| Flyway | PostgreSQL | Schema migrations on startup |
| docker-compose app | docker-compose db | `POSTGRES_HOST=db` |

## Excluded from Tree

- `node_modules/`, `frontend/dist/`, `target/` — build artifacts
- `.git/`, `.claude/`, `.agents/` — tooling (not application code)
- `_bmad-output/` — BMad workflow outputs (empty)

---

_Documentation generated by BMAD Method `document-project` workflow_
