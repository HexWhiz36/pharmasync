# AI Usage & Engineering Verification Log (C11)

## 1. Tools & Environment Used
- **AI Coding Assistant:** Antigravity agentic coding workflow (with interactive codebase editing, Maven execution, Docker Compose validation, and Python QA orchestration).
- **Verification Toolchain:** Java 21 (`21.0.13.1`), Apache Maven `3.10.3`, Spring Boot `4.0.10`, JUnit 5, ArchUnit `1.5.1`, Testcontainers `2.0.5` (`postgres:16-alpine`), Docker Desktop `29.5.3`, Python `3.14.6` live HTTP & TCP throttling harness.

---

## 2. Key Prompts & Phased Workflow

1. **Phase 1 — Pure Domain & Core Patterns:** Scoped `shared-domain` as a framework-free Java 21 library implementing Composite (`PackUnit`), State (`BatchState`), Command (`BranchOperation`), Strategy (`FefoPickingStrategy`, `DeterministicConflictResolver`), and Hardware Ports (`BarcodeScannerPort`, `ReceiptPrinterPort`) with unit tests (`mvn test`).
2. **Phase 2 — Central Head Office Service:** Generated PostgreSQL entities, Spring Data JPA repositories, role-based Spring Security (`ROLE_HQ_ADMIN`, `ROLE_BRANCH_DEVICE`), Observer listeners (`HqDomainEventListener`), idempotent sync replay (`SyncReplayService`), RFC 9457 `ProblemDetail` (`GlobalExceptionHandler`), OpenAPI, ECS JSON logging, and Thymeleaf dashboard (`dashboard.html`).
3. **Phase 3 — Offline Branch POS Node:** Generated embedded H2 POS entities, atomic `@Transactional` Outbox + Unit of Work (`PosOperationService`), scheduled `RestClient` sync with exponential backoff (`SyncWorkerService`), mock adapters in `infrastructure.adapter`, and Thymeleaf counter UI (`pos.html`).
4. **Phase 4 — Architecture & Integration Tests + CI:** Added `ArchitectureRulesTest` (ArchUnit), `@WebMvcTest` slice tests, `HeadOfficePostgresTest` (Testcontainers), and `.github/workflows/ci.yml`.
5. **Phase 5 — Containerization:** Created multi-stage Dockerfiles and memory-bounded `docker-compose.yml`.
6. **Phase 6 — Live QA1–QA5 Benchmarks & Evidence:** Built and executed `scripts/qa/run_qa_suite.py` against real JARs, PostgreSQL 16, and a 256 kbps TCP throttling proxy, capturing raw metrics in `docs/evidence-report.md`.
7. **Phase 7 — Architecture Documentation:** Produced C4 Mermaid diagrams, 4 ADRs, ATAM utility tree, pattern table, AI usage log, and live defense guide.

---

## 3. Concrete Cases Where AI-Generated Code/Config Failed & How It Was Caught and Fixed

### Case 1: Spring Boot 4 / Jackson 3 `write-dates-as-timestamps` Property Failure
- **What the AI generated initially:** `spring.jackson.serialization.write-dates-as-timestamps: false` in `head-office/src/main/resources/application.yml` (a standard Spring Boot 3 / Jackson 2 configuration property).
- **How it was detected:** Running `mvn.cmd test` on Phase 2 caused `HeadOfficeApplicationTests` to fail `ApplicationContext` startup with:
  `IllegalArgumentException: No enum constant tools.jackson.databind.SerializationFeature.write-dates-as-timestamps`.
- **Root cause & fix:** Spring Boot `4.0.10` migrates to Jackson 3 (`tools.jackson.databind`), which removed `WRITE_DATES_AS_TIMESTAMPS` from `SerializationFeature` and outputs ISO-8601 dates by default. Removed the deprecated property from `application.yml` and re-verified `mvn.cmd test`.

### Case 2: ArchUnit `failOnEmptyShould` & Jackson 3 `FAIL_ON_NULL_FOR_PRIMITIVES`
- **What the AI generated initially:**
  1. `ArchitectureRulesTest.adaptersMustOnlyLiveInInfrastructureAdapter` in `head-office` without `.allowEmptyShould(true)`.
  2. `HeadOfficeWebMvcSliceTest` sending a partial 2-field JSON payload (`{"sku":"","genericName":"Paracetamol"}`) to test Bean Validation, while `GlobalExceptionHandler` lacked an `HttpMessageNotReadableException` handler.
- **How it was detected:** Running `mvn.cmd test` in Phase 4 failed two checks:
  1. ArchUnit failed because `head-office` contains zero `*Adapter` classes.
  2. `HeadOfficeWebMvcSliceTest` returned HTTP `400` with an empty response body (`json can not be null or empty`) instead of RFC 9457 `ProblemDetail`.
- **Root cause & fix:** Jackson 3 enables `FAIL_ON_NULL_FOR_PRIMITIVES` by default, so missing primitive `int`/`boolean` fields in the partial JSON threw `HttpMessageNotReadableException` before Bean Validation ran. Added `.allowEmptyShould(true)` to `head-office`'s `ArchitectureRulesTest`, added `@ExceptionHandler(HttpMessageNotReadableException.class)` to both `GlobalExceptionHandler` classes, and sent a complete DTO payload with blank `sku` in the slice test.

### Case 3: Stateless HTTP Basic BCrypt CPU Bottleneck & JPA `merge()` Extra `SELECT`
- **What the AI generated initially:** Standard `PasswordEncoderFactories.createDelegatingPasswordEncoder()` (BCrypt cost=10) on stateless `/api/**` chains (`SessionCreationPolicy.STATELESS`) and `ProcessedBranchOperationEntity` without `Persistable<UUID>`.
- **How it was detected:** Live execution of `scripts/qa/run_qa_suite.py` (QA1: 5,000 offline sales) timed out past 300s on `branch-pos` (saturating CPU at ~75 ms/request) and hit a 30s sync socket timeout on `head-office`.
- **Root cause & fix:** Stateless HTTP Basic executed full BCrypt hashing on every single API request, and Spring Data JPA `save()` issued a redundant `SELECT` before `INSERT` on client-assigned UUIDs. Added `CachingVerificationPasswordEncoder` (caching verified SHA-256 credential digests in memory with constant-time `MessageDigest.isEqual`) in both `SecurityConfig` classes and implemented `Persistable<UUID>` on `ProcessedBranchOperationEntity`. QA1 subsequently completed 5,000 sales in `26.91s` and synced in `46.771s` (`106.9 ops/sec`), and QA3 barcode scan latency reached `4.63–8.68 ms` p95.

### Case 4: Lost Update on `nextLogicalClock` During Concurrent Online Checkout & Background Sync
- **What the AI generated initially:** `PosOperationService` locked `BranchSyncStateEntity` via `findByIdForUpdate`, while `SyncWorkerService.applySyncResponse()` read `BranchSyncStateEntity` without a lock (`findById`) inside a self-invoked `@Transactional` method and overwrote the whole entity.
- **How it was detected:** Live QA3 `ONLINE` load testing failed at Checkout #18 with `HTTP 500 Internal Server Error` right when the 3-second `@Scheduled` background sync fired concurrently.
- **Root cause & fix:** Self-invocation bypassed `@Transactional`, and the unlocked read overwrote `nextLogicalClock` with a stale value, causing a unique-key collision on `outbox_operations.logical_clock`. Refactored `SyncWorkerService` to use `TransactionTemplate` and acquire `findByIdForUpdate(SINGLETON_ID)` at the start of `applySyncResponse()` and `recordSyncFailure()`. Re-running QA3 passed all 100 online checkouts (`p95 = 55.86 ms`) and 100 offline checkouts (`p95 = 21.44 ms`) with zero errors.
