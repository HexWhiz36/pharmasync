# PharmaSync Debug Notes (Real Build & Test Failures Encountered)

## Issue 1: Spring Boot 4 / Jackson 3 `SerializationFeature.write-dates-as-timestamps` Binding Failure (Phase 2)
- **Command**: `mvn.cmd test` (Phase 2, `head-office`)
- **Symptom**: `HeadOfficeApplicationTests` failed to load `ApplicationContext` with:
  `BindException: Failed to bind properties under 'spring.jackson.serialization' to java.util.Map<tools.jackson.databind.SerializationFeature, java.lang.Boolean>`
  `Caused by: java.lang.IllegalArgumentException: No enum constant tools.jackson.databind.SerializationFeature.write-dates-as-timestamps`
- **Root Cause**: Spring Boot 4.0.10 migrates from Jackson 2 to Jackson 3 (`tools.jackson.databind`), where `WRITE_DATES_AS_TIMESTAMPS` was removed from `SerializationFeature` (moved to `DateTimeFeature`) and ISO-8601 formatting is enabled by default.
- **Fix**: Removed the legacy Spring Boot 3 property `spring.jackson.serialization.write-dates-as-timestamps: false` from `head-office/src/main/resources/application.yml`.

## Issue 2: ArchUnit `failOnEmptyShould` on `head-office` Adapter Rule (Phase 4)
- **Command**: `mvn.cmd test` (Phase 4, `head-office`)
- **Symptom**: `ArchitectureRulesTest.adaptersMustOnlyLiveInInfrastructureAdapter` failed with `Rule ... failed to check any classes`.
- **Root Cause**: `head-office` contains no `*Adapter` classes (hardware adapters reside in `branch-pos`), and ArchUnit defaults to failing when a `classes().that(...)` selector matches zero classes.
- **Fix**: Added `.allowEmptyShould(true)` to `adaptersMustOnlyLiveInInfrastructureAdapter` in `head-office`'s `ArchitectureRulesTest`.

## Issue 3: Jackson 3 `FAIL_ON_NULL_FOR_PRIMITIVES` & Missing `HttpMessageNotReadableException` Handler (Phase 4)
- **Command**: `mvn.cmd test` (Phase 4, `HeadOfficeWebMvcSliceTest`)
- **Symptom**: `shouldReturnRfc9457ProblemDetailOnInvalidMedicinePayload` returned HTTP 400 with empty body (`json can not be null or empty`).
- **Root Cause**: Jackson 3 (`tools.jackson.databind`) enables `FAIL_ON_NULL_FOR_PRIMITIVES` by default, so omitting primitive `int`/`boolean` fields in the partial JSON test payload raised `HttpMessageNotReadableException`, which `GlobalExceptionHandler` did not yet catch.
- **Fix**: Added `@ExceptionHandler(HttpMessageNotReadableException.class)` returning RFC 9457 `ProblemDetail` to `GlobalExceptionHandler` in both `head-office` and `branch-pos`, and sent a complete DTO payload with blank `sku` in `HeadOfficeWebMvcSliceTest` to exercise Bean Validation (`MethodArgumentNotValidException`).

## Issue 4: Surefire Fork Hang on HikariPool Shutdown After Testcontainers Stop (Phase 4)
- **Command**: `mvn.cmd test` (Phase 4, `HeadOfficePostgresTest`)
- **Symptom**: `HikariPool-2 - Failed to validate connection ...` warnings during JVM shutdown hook and `Surefire is going to kill self fork JVM`.
- **Root Cause**: JUnit `@Testcontainers` stopped the PostgreSQL container before Spring's cached `ApplicationContext` closed `HikariPool` in the JVM shutdown hook.
- **Fix**: Annotated `HeadOfficePostgresTest` with `@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)` so Spring closes `HikariPool` cleanly before the container shuts down.

## Issue 5: Stateless HTTP Basic BCrypt CPU Bottleneck During QA1 (5,000 Sales) & QA3 Latency Checks
- **Command**: `python scripts/qa/run_qa_suite.py` (QA1: 5,000 offline `POST /api/v1/pos/sales` calls)
- **Symptom**: Recording 5,000 HTTP Basic requests timed out past 300 seconds with `branch-pos` saturating 1 CPU core (~75 ms per request).
- **Root Cause**: Both `SecurityConfig` classes use `SessionCreationPolicy.STATELESS` with `DelegatingPasswordEncoder` (BCrypt cost=10), causing Spring Security to execute a full ~70 ms BCrypt key derivation on every single HTTP request. This would also breach QA3's `< 50 ms` p95 barcode lookup target.
- **Fix**: Wrapped the delegating BCrypt `PasswordEncoder` in `CachingVerificationPasswordEncoder` (in both `branch-pos` and `head-office` `SecurityConfig`), caching SHA-256 digests of verified credentials (constant-time `MessageDigest.isEqual`) after the first BCrypt verification.

## Issue 6: QA1 Sync Socket Timeout (30s) & Spring Data JPA `merge()` Extra SELECT on Pre-Assigned UUIDs
- **Command**: `powershell -ExecutionPolicy Bypass -File scripts/qa/run-all-qa.ps1` (QA1: syncing 5,000 offline ops)
- **Symptom**: `POST /api/v1/pos/sync/trigger` hit Python `http.client.HTTPConnection(..., timeout=30)` `TimeoutError: timed out`.
- **Root Cause**:
  1. The QA harness HTTP client used a 30-second socket timeout for an endpoint draining 5,000 operations (where QA1's target is `< 5 minutes`).
  2. `ProcessedBranchOperationEntity` used a client-assigned `UUID` (`opId`) without implementing `Persistable<UUID>`, causing Spring Data JPA `save()` to issue an extra `SELECT` via `EntityManager.merge()` before every `INSERT` (5,000 extra round-trips to PostgreSQL).
- **Fix**: Implemented `Persistable<UUID>` (`isNew` flag with `@PostLoad`/`@PostPersist`) on `ProcessedBranchOperationEntity` so inserts skip the redundant `merge()` `SELECT`, and raised the QA harness `http_json` timeout to 320 seconds.

## Issue 7: Lost Update on `BranchSyncStateEntity.nextLogicalClock` During Concurrent Online Checkout + Background Sync (QA3)
- **Command**: `python scripts/qa/run_qa_suite.py --tests QA3` (Online 5-item checkouts while `@Scheduled` sync runs every 3s)
- **Symptom**: Checkout #18 failed with HTTP `500 Internal Server Error` when background sync committed concurrently with `POST /api/v1/pos/checkouts`.
- **Root Cause**: `PosOperationService.recordCheckout()` acquired a `PESSIMISTIC_WRITE` lock (`findByIdForUpdate`) on `BranchSyncStateEntity` before incrementing `nextLogicalClock`, whereas `SyncWorkerService.applySyncResponse()` and `recordSyncFailure()` read `BranchSyncStateEntity` without a lock (`findById`) and saved the whole row back, overwriting `nextLogicalClock` with a stale value and causing a unique-constraint collision on `outbox_operations.logical_clock`.
- **Fix**: Updated `SyncWorkerService.applySyncResponse()` and `recordSyncFailure()` to acquire `findByIdForUpdate(SINGLETON_ID)` at the start of the `TransactionTemplate` block, establishing consistent lock ordering and preventing lost updates on `nextLogicalClock`.
