# PharmaSync Quality Attributes Evidence Report (C9)

**Project:** PharmaSync — Offline-First Inventory and Point of Sale for Pharmacy Chains  
**Verification Environment:** Java 21 (`21.0.13.1`), Spring Boot `4.0.10`, PostgreSQL `16-alpine` (Docker), Embedded H2 (PostgreSQL mode), Python `3.14.6` live QA harness (`scripts/qa/run_qa_suite.py`)  
**Build & Test Verification:** `mvn verify` — **32/32 tests PASS** (`shared-domain`: 10, `head-office`: 12 including ArchUnit, `@WebMvcTest`, and Testcontainers PostgreSQL 16; `branch-pos`: 10 including ArchUnit and `@WebMvcTest`).

---

## 1. QA1–QA5 Summary Table

| ID | Quality Attribute | Target / Acceptance Criterion | Actual Measured Result | Status |
|---|---|---|---|---|
| **QA1** | Offline Continuity (72h simulation) | Sync 5,000 offline sales after reconnect in `< 300s` (5 min); 0 lost, 0 duplicated | **46.771s** (`106.9 ops/sec`); `5,000` sales recorded offline in `26.91s`; HQ processed `5,001` ops (1 receive + 5,000 sales); **0 lost, 0 duplicates**; converged stock = `1,000` | **PASS** |
| **QA2** | Convergence / Chaos Run | 3 branches + random disconnects + transfers + price change + recall -> exact batch stock convergence (`stock == receipts - sales ± transfers ± adjustments`) | **3 branches, 6 batches verified** (`BR-001`, `BR-002`, `BR-003`); **0 discrepancies** across all 6 batches; `4` offline price variance records logged; `QA2-B1` state propagated as `RECALLED` | **PASS** |
| **QA3** | Checkout Speed (Online & Offline) | 5-item checkout `p95 < 300 ms`; barcode lookup `p95 < 50 ms` (both online & offline) | **Online:** Scan `p95 = 8.68 ms`, 5-item checkout `p95 = 55.86 ms`<br>**Offline:** Scan `p95 = 4.63 ms`, 5-item checkout `p95 = 21.44 ms` | **PASS** |
| **QA4** | Safety Guards | `0` expired batch sales; `0` post-recall sales after branch sync; `0` Rx-only sales missing `prescriberRegNo`, `patientName`, or `prescriptionDate` | Expired sale blocked (`HTTP 409`); post-recall sale blocked (`HTTP 409`); all 3 incomplete Rx variants blocked (`HTTP 400`); complete Rx allowed (`HTTP 201`) | **PASS** |
| **QA5** | Low Bandwidth & Resumable Sync | Sync 800 sales over 256 kbps throttled link in `< 60s`; mid-sync interrupt & resume without resending acked ops | Total throttled sync = **18.77s** (`10.43s` Phase 1 + `8.34s` Phase 2), `326,355` bytes; `400` pending after batch-5 cut; **only 4 batches** (400 remaining ops) sent on resume; HQ total = `801` ops (0 duplicates) | **PASS** |

---

## 2. Latency & Sync Throughput Visualization

### 2.1 QA3 Latency Comparison (Online vs. Offline, in ms)

```mermaid
xychart-beta
    title "QA3 Latency Percentiles (ms) — Online vs Offline"
    x-axis ["Scan p50", "Scan p95", "Scan Max", "Checkout p50", "Checkout p95", "Checkout Max"]
    y-axis "Latency (ms)" 0 --> 120
    bar [5.7, 8.68, 21.38, 24.74, 55.86, 100.19]
    bar [3.47, 4.63, 8.73, 16.55, 21.44, 51.48]
```

```text
QA3 Latency Budget vs Measured p95
------------------------------------------------------------
Barcode Lookup Target  | [##################################################] 50.00 ms
Online  Scan p95       | [#########]                                           8.68 ms
Offline Scan p95       | [#####]                                               4.63 ms

5-Item Checkout Target | [##################################################] 300.0 ms
Online  Checkout p95   | [#########]                                          55.86 ms
Offline Checkout p95   | [####]                                               21.44 ms
```

### 2.2 Sync Throughput & Resumable Bandwidth (QA1 vs. QA5)

```mermaid
xychart-beta
    title "Sync Duration vs Target Budget (seconds)"
    x-axis ["QA1 Actual (5k ops)", "QA1 Target Max", "QA5 Actual (800 ops @ 256kbps)", "QA5 Target Max"]
    y-axis "Duration (seconds)" 0 --> 320
    bar [46.77, 300, 18.77, 60]
```

```text
QA5 256 kbps Resumable Sync Timeline (800 Outbox Sales, Batch Size = 100)
--------------------------------------------------------------------------
Phase 1 (Batches 1-4 ACKed, TCP cut at Batch 5): 10.43s | [#### 400 ACKed ####]--X (cut)
Phase 2 (Resume from clock 401, Batches 5-8)   :  8.34s |                      [#### 400 ACKed ####]
Total Active Sync Time Over 256 kbps           : 18.77s (Target < 60.0s) | 326,355 bytes transferred
```

---

## 3. Embedded Raw Verification Outputs

All raw logs were captured directly from live executions of [run_qa_suite.py](file:///d:/Downloads/Shaon/pharmasync/scripts/qa/run_qa_suite.py) and persisted under [docs/evidence/raw-outputs/](file:///d:/Downloads/Shaon/pharmasync/docs/evidence/raw-outputs).

### 3.1 QA1 — Offline Continuity ([qa1_offline_continuity.txt](file:///d:/Downloads/Shaon/pharmasync/docs/evidence/raw-outputs/qa1_offline_continuity.txt))

```text
=== QA1: Offline Continuity (72h Simulation, 5,000 Offline Sales) ===
HQ stopped (branch BR-001 operating 100% offline).
Recorded 5,000 offline POS sales in 26.91s.
Pre-reconnect outbox pendingOperationsCount=5000
Sync completed in 46.771s (106.9 ops/sec), target < 300.0s -> PASS
HQ processedOperationsCount=5001 (1 receive + 5,000 sales, 0 lost, 0 duplicates)
Converged stock on batch 254ca343-a400-493b-b63e-d52702be379d: HQ=1000, Branch=1000
```

### 3.2 QA2 — Convergence & Chaos Run ([qa2_convergence_chaos.txt](file:///d:/Downloads/Shaon/pharmasync/docs/evidence/raw-outputs/qa2_convergence_chaos.txt))

```text
=== QA2: Convergence / Chaos Run (3 Branches, Disconnects, Transfers, Price Change, Recall) ===
HQ updated MED-A DHAKA price 6.00 -> 7.50 while BR-002 is offline.
Simulated mid-chaos HQ disconnect at step 10 (BR-001 sync gracefully failed/queued).
HQ reconnected at step 20.
HQ issued recall on batch QA2-B1.
HQ recorded 4 price variance record(s) from offline stale-price sale.
  BR-001 Med-A: expected=467, HQ=467, Branch=467 (receipts=500, sales=7, returns=2, t_in=0, t_out=30, adj=2) -> MATCH
  BR-001 Med-B: expected=495, HQ=495, Branch=495 (receipts=500, sales=5, returns=0, t_in=0, t_out=0, adj=0) -> MATCH
  BR-002 Med-A: expected=516, HQ=516, Branch=516 (receipts=500, sales=17, returns=3, t_in=30, t_out=0, adj=0) -> MATCH
  BR-002 Med-B: expected=480, HQ=480, Branch=480 (receipts=500, sales=12, returns=10, t_in=0, t_out=20, adj=2) -> MATCH
  BR-003 Med-A: expected=491, HQ=491, Branch=491 (receipts=500, sales=11, returns=0, t_in=0, t_out=0, adj=2) -> MATCH
  BR-003 Med-B: expected=517, HQ=517, Branch=517 (receipts=500, sales=4, returns=1, t_in=20, t_out=0, adj=0) -> MATCH
All 3 branches & HQ converged with 0 stock discrepancies and recall state propagated -> PASS
```

### 3.3 QA3 — Checkout Speed ([qa3_checkout_speed.txt](file:///d:/Downloads/Shaon/pharmasync/docs/evidence/raw-outputs/qa3_checkout_speed.txt))

```text
=== QA3: Checkout Speed (5-Item Checkout p95 < 300ms, Barcode Lookup p95 < 50ms) ===
[ONLINE] Barcode scan (n=200): p50=5.7ms, p95=8.68ms, max=21.38ms (target < 50ms)
[ONLINE] 5-item checkout (n=100): p50=24.74ms, p95=55.86ms, max=100.19ms (target < 300ms)
[OFFLINE] Barcode scan (n=200): p50=3.47ms, p95=4.63ms, max=8.73ms (target < 50ms)
[OFFLINE] 5-item checkout (n=100): p50=16.55ms, p95=21.44ms, max=51.48ms (target < 300ms)
QA3 latency thresholds satisfied both online and offline -> PASS
```

> Note: `k6` is not installed in this Windows test environment, so the live HTTP benchmark in [run_qa_suite.py](file:///d:/Downloads/Shaon/pharmasync/scripts/qa/run_qa_suite.py) executed the measurements directly, and an equivalent runnable k6 script is included at [checkout-load.js](file:///d:/Downloads/Shaon/pharmasync/scripts/qa/checkout-load.js).

### 3.4 QA4 — Safety Guards ([qa4_safety_guards.txt](file:///d:/Downloads/Shaon/pharmasync/docs/evidence/raw-outputs/qa4_safety_guards.txt))

```text
=== QA4: Safety Assertions (Expired=0, Post-Recall=0, Missing-Rx=0) ===
Expired batch sale blocked: HTTP 409, title='Insufficient Sellable Stock'
Recalled batch sale blocked post-sync: HTTP 409, title='Insufficient Sellable Stock'
Rx sale blocked (missing prescriberRegNo): HTTP 400, title='Prescription Required'
Rx sale blocked (missing patientName): HTTP 400, title='Prescription Required'
Rx sale blocked (missing prescriptionDate): HTTP 400, title='Prescription Required'
Complete Rx sale permitted: HTTP 201 -> PASS
```

### 3.5 QA5 — Low Bandwidth & Resumable Sync ([qa5_low_bandwidth_resumable.txt](file:///d:/Downloads/Shaon/pharmasync/docs/evidence/raw-outputs/qa5_low_bandwidth_resumable.txt))

```text
=== QA5: Low Bandwidth (256 kbps) & Resumable Mid-Sync Interruption (800 Sales) ===
Phase 1 (interrupted at batch 5 over 256 kbps): elapsed=10.43s, pendingOperationsCount=400, lastAckedLogicalClock=401
Phase 2 (resumed over 256 kbps): elapsed=8.34s, resume_batches_sent=4 (only remaining 400 ops)
Total throttled sync duration=18.77s (target < 60.0s), total_bytes=326355, HQ processedOperationsCount=801 -> PASS
```

---

## 4. Real Failed Runs, Bugs Found, and Fixes Applied

The following real failures were encountered during build, automated tests, and QA execution (logged in [DEBUG_NOTES.md](file:///d:/Downloads/Shaon/pharmasync/DEBUG_NOTES.md)):

1. **Spring Boot 4 / Jackson 3 `SerializationFeature.write-dates-as-timestamps` Binding Failure (Phase 2)**
   - **Failure:** `HeadOfficeApplicationTests` failed `ApplicationContext` startup with `IllegalArgumentException: No enum constant tools.jackson.databind.SerializationFeature.write-dates-as-timestamps`.
   - **Cause:** Spring Boot `4.0.10` uses Jackson 3 (`tools.jackson.databind`), where `WRITE_DATES_AS_TIMESTAMPS` was moved out of `SerializationFeature` and ISO-8601 output is the default.
   - **Fix:** Removed `spring.jackson.serialization.write-dates-as-timestamps: false` from [head-office/src/main/resources/application.yml](file:///d:/Downloads/Shaon/pharmasync/head-office/src/main/resources/application.yml).

2. **ArchUnit `failOnEmptyShould` on `head-office` Adapter Rule (Phase 4)**
   - **Failure:** `ArchitectureRulesTest.adaptersMustOnlyLiveInInfrastructureAdapter` failed on `head-office` because no `*Adapter` classes exist in `head-office`.
   - **Cause:** ArchUnit fails when a `classes().that(...)` rule matches zero classes unless explicitly allowed.
   - **Fix:** Added `.allowEmptyShould(true)` in [head-office/src/test/java/com/pharmasync/hq/ArchitectureRulesTest.java](file:///d:/Downloads/Shaon/pharmasync/head-office/src/test/java/com/pharmasync/hq/ArchitectureRulesTest.java).

3. **Jackson 3 `FAIL_ON_NULL_FOR_PRIMITIVES` & Missing `HttpMessageNotReadableException` Handler (Phase 4)**
   - **Failure:** `HeadOfficeWebMvcSliceTest.shouldReturnRfc9457ProblemDetailOnInvalidMedicinePayload` returned HTTP 400 with an empty body (`json can not be null or empty`).
   - **Cause:** Jackson 3 enables `FAIL_ON_NULL_FOR_PRIMITIVES` by default, so omitting primitive fields in the partial JSON payload raised `HttpMessageNotReadableException` instead of `MethodArgumentNotValidException`.
   - **Fix:** Added `@ExceptionHandler(HttpMessageNotReadableException.class)` returning RFC 9457 `ProblemDetail` in both `GlobalExceptionHandler` classes ([head-office](file:///d:/Downloads/Shaon/pharmasync/head-office/src/main/java/com/pharmasync/hq/controller/GlobalExceptionHandler.java), [branch-pos](file:///d:/Downloads/Shaon/pharmasync/branch-pos/src/main/java/com/pharmasync/branch/controller/GlobalExceptionHandler.java)) and provided a full DTO with blank `sku` in [HeadOfficeWebMvcSliceTest.java](file:///d:/Downloads/Shaon/pharmasync/head-office/src/test/java/com/pharmasync/hq/HeadOfficeWebMvcSliceTest.java).

4. **Surefire Fork Hang on `HikariPool` Shutdown After Testcontainers Stop (Phase 4)**
   - **Failure:** `HikariPool-2 - Failed to validate connection` warnings and `Surefire is going to kill self fork JVM` after `HeadOfficePostgresTest`.
   - **Cause:** JUnit `@Testcontainers` stopped the PostgreSQL container before Spring's cached `ApplicationContext` closed `HikariPool` in the JVM shutdown hook.
   - **Fix:** Annotated [HeadOfficePostgresTest.java](file:///d:/Downloads/Shaon/pharmasync/head-office/src/test/java/com/pharmasync/hq/HeadOfficePostgresTest.java) with `@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)`.

5. **Stateless HTTP Basic BCrypt CPU Bottleneck During QA1 (5,000 Sales) & QA3**
   - **Failure:** QA1 timed out after > 300s recording 5,000 offline `POST /api/v1/pos/sales` calls (~75 ms CPU per request).
   - **Cause:** `SessionCreationPolicy.STATELESS` with `DelegatingPasswordEncoder` (BCrypt cost=10) executed full BCrypt key derivation on every HTTP request.
   - **Fix:** Wrapped the delegating BCrypt encoder in `CachingVerificationPasswordEncoder` in [branch-pos SecurityConfig](file:///d:/Downloads/Shaon/pharmasync/branch-pos/src/main/java/com/pharmasync/branch/config/SecurityConfig.java) and [head-office SecurityConfig](file:///d:/Downloads/Shaon/pharmasync/head-office/src/main/java/com/pharmasync/hq/config/SecurityConfig.java), verifying cached SHA-256 credential digests in constant time after initial BCrypt validation.

6. **QA1 Sync Timeout (30s) & Spring Data JPA `merge()` Extra `SELECT` on Client-Assigned UUIDs**
   - **Failure:** Syncing 5,000 outbox operations hit a 30s client socket timeout; `ProcessedBranchOperationEntity` issued an extra `SELECT` before every `INSERT`.
   - **Cause:** Client-assigned `UUID opId` without `Persistable<UUID>` caused `SimpleJpaRepository.save()` to call `EntityManager.merge()`.
   - **Fix:** Implemented `Persistable<UUID>` (`isNew` with `@PostLoad`/`@PostPersist`) on [ProcessedBranchOperationEntity.java](file:///d:/Downloads/Shaon/pharmasync/head-office/src/main/java/com/pharmasync/hq/domain/ProcessedBranchOperationEntity.java) and set QA sync socket timeout to `320s`.

7. **Lost Update on `BranchSyncStateEntity.nextLogicalClock` During Concurrent Online Checkout + Background Sync (QA3)**
   - **Failure:** Checkout #18 in QA3 `ONLINE` mode failed with `HTTP 500 Internal Server Error` when `@Scheduled` sync ran concurrently every 3 seconds.
   - **Cause:** `PosOperationService.recordCheckout()` locked `BranchSyncStateEntity` via `findByIdForUpdate`, whereas `SyncWorkerService.applySyncResponse()` read it via unlocked `findById` and overwrote `nextLogicalClock` with a stale value, causing a unique-constraint collision on `outbox_operations.logical_clock`.
   - **Fix:** Updated [SyncWorkerService.java](file:///d:/Downloads/Shaon/pharmasync/branch-pos/src/main/java/com/pharmasync/branch/service/SyncWorkerService.java) to use `TransactionTemplate` and acquire `findByIdForUpdate(SINGLETON_ID)` at the start of `applySyncResponse()` and `recordSyncFailure()`.

---

## 5. Reproducibility Commands

```powershell
# Full unit, WebMvcTest slice, ArchUnit, and Testcontainers PostgreSQL 16 verification
mvn verify

# Single-command build + live QA1-QA5 suite
powershell -ExecutionPolicy Bypass -File scripts/qa/run-all-qa.ps1

# Optional k6 load test for QA3 against a running branch-pos node
k6 run -e BRANCH_BASE_URL=http://localhost:8081 -e MEDICINE_IDS=<id1>,<id2>,<id3>,<id4>,<id5> scripts/qa/checkout-load.js
```
