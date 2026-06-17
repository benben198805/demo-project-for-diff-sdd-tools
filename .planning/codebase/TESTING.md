# Testing Patterns

**Analysis Date:** 2026-06-17

## Test Framework

**Backend runner:**
- JUnit 5 via Spring Boot Test
- MockMvc for controller tests (`@WebMvcTest` or `@SpringBootTest` + `@AutoConfigureMockMvc`)
- AssertJ for fluent assertions in integration tests

**Frontend runner:**
- Vitest 2.1 with jsdom environment
- Testing Library React 16 for component rendering
- `@testing-library/jest-dom` matchers in `frontend/src/test/setup.ts`

**Run Commands:**
```bash
# Backend unit + controller tests (excludes integration/)
mvn test

# Backend integration tests (Testcontainers)
mvn verify

# Frontend tests
cd frontend && npm test

# Frontend watch mode
cd frontend && npm run test:watch

# Frontend coverage
cd frontend && npm run test:coverage

# Full stack perf (Docker + k6)
# Triggered via GitHub Actions .github/workflows/perf.yml
```

## Test File Organization

**Backend location:**
- Unit/service tests: `src/test/java/com/llmanalytics/service/`
- Controller tests: `src/test/java/com/llmanalytics/api/`
- Integration tests: `src/test/java/com/llmanalytics/integration/`

**Frontend location:**
- Colocated with components: `frontend/src/pages/**/*.test.tsx`
- Test setup: `frontend/src/test/setup.ts`

**Naming:**
- Java: `*Test.java` (Surefire includes `**/*Test.java`, excludes `**/integration/**`)
- TypeScript: `*.test.tsx` alongside source

**Structure:**
```
src/test/java/com/llmanalytics/
├── api/           # MockMvc controller tests
├── service/       # Service unit tests (mocked repos)
└── integration/   # Full Spring context + Testcontainers

frontend/src/pages/
├── Dashboard/Dashboard.test.tsx
├── Comparison/Comparison.test.tsx
└── Interactions/Interactions.test.tsx
```

## Test Structure

**Java controller test pattern:**
```java
@WebMvcTest(InteractionController.class)
class InteractionControllerTest {
    @Autowired MockMvc mockMvc;
    @MockBean InteractionService interactionService;

    @Test
    void create_returns201() throws Exception {
        // given mock service response
        // when POST /api/interactions with JSON body + X-API-Key header
        // then expect 201 and SuccessEnvelope shape
    }
}
```

**Java integration test pattern:**
```java
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class IngestIntegrationTest {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) { /* JDBC from container */ }

    @Test
    void fullIngestAndRetrieveCycle() throws Exception { /* POST then GET with API key */ }
}
```

**Frontend component test pattern:**
```typescript
vi.mock('../../services/interactionsService', () => ({ listInteractions: vi.fn().mockResolvedValue(...) }));

describe('InteractionsList', () => {
  it('renders heading', () => {
    render(<QueryClientProvider>...</QueryClientProvider>);
    expect(screen.getByRole('heading', { name: /interactions/i })).toBeTruthy();
  });
});
```

**Patterns:**
- Backend integration tests use real PostgreSQL via Testcontainers
- Controller tests mock service layer
- Frontend tests mock service modules, wrap with `QueryClientProvider`
- API key header `X-API-Key: dev-key-change-in-production` in backend tests

## Mocking

**Backend:**
- `@MockBean` for Spring context tests
- Manual mocks (Mockito) in pure service unit tests
- No mocking of PostgreSQL in integration tests — real DB container

**Frontend:**
- Vitest `vi.mock()` at module level for services
- `vi.fn().mockResolvedValue()` for async API responses
- React Query configured with `retry: false` in tests

**What to mock:**
- Repositories and external services in unit/controller tests
- HTTP services in frontend component tests

**What NOT to mock:**
- PostgreSQL in integration tests
- React Query provider (use real QueryClient with test options)

## Fixtures and Factories

**Backend:**
- Inline construction of `CreateInteractionRequest` in integration tests
- `SampleDataLoader` provides runtime demo data (tested in `SampleDataLoaderTest`)

**Frontend:**
- Inline mock response objects in `vi.mock` factory functions
- No shared fixtures directory

## Coverage

**Requirements:**
- No enforced coverage threshold in CI for unit tests
- SpotBugs/Checkstyle run on verify but do not fail build (`failOnError: false`)
- Performance workflow validates load behavior, not line coverage

**Configuration:**
- Frontend: `@vitest/coverage-v8` via `npm run test:coverage`
- Backend: JaCoCo not configured in `pom.xml`

## Test Types

**Unit Tests:**
- Service logic with mocked repositories (`InteractionServiceTest`, `DashboardServiceTest`)
- Fast, no Spring context unless `@ExtendWith` needed

**Controller Tests:**
- MockMvc + `@WebMvcTest` or full context for auth filter behavior
- Verify HTTP status, JSON envelope shape, validation errors

**Integration Tests:**
- `@SpringBootTest` + Testcontainers PostgreSQL
- Full ingest → retrieve cycle (`IngestIntegrationTest`)
- Failsafe plugin runs `**/integration/**` on `mvn verify`

**E2E Tests:**
- Not implemented in repo
- k6 scripts in perf workflow exercise API under load (not UI E2E)

## Common Patterns

**Async testing (frontend):**
```typescript
it('loads data', async () => {
  renderList();
  expect(await screen.findByText(/gpt-4o/i)).toBeTruthy();
});
```

**Auth in backend tests:**
```java
mockMvc.perform(post("/api/interactions")
    .header("X-API-Key", API_KEY)
    .contentType(MediaType.APPLICATION_JSON)
    .content(objectMapper.writeValueAsString(req)))
    .andExpect(status().isCreated());
```

**Snapshot testing:**
- Not used

---

*Testing analysis: 2026-06-17*
*Update when test patterns change*
