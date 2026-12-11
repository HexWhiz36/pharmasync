# PharmaSync Quality Attribute Utility Tree & Mini-ATAM Analysis

## 1. Quality Attribute Utility Tree

```mermaid
flowchart LR
    Root["PharmaSync Utility"] --> Avail["Availability & Offline Continuity"]
    Root --> Cons["Consistency & Convergence"]
    Root --> Perf["Performance & Bandwidth"]
    Root --> Safe["Clinical & Regulatory Safety"]
    Root --> Mod["Modifiability & Isolation"]

    Avail --> S1["QA1: 72h Offline Continuity\n(5,000 ops sync < 5m, 0 loss)"]
    Cons --> S2["QA2: Multi-Branch Convergence\n(Chaos run -> 0 stock drift)"]
    Perf --> S3["QA3: POS Checkout Latency\n(5-item p95 < 300ms, scan < 50ms)"]
    Perf --> S5["QA5: 256 kbps Resumable Sync\n(800 ops < 60s, no resend of acks)"]
    Safe --> S4["QA4: Dispensing Safety\n(0 expired/recalled/incomplete-Rx)"]
    Mod --> S6["QA6: Domain & Adapter Isolation\n(ArchUnit 0 violations)"]
```

---

## 2. Six Concrete Quality Attribute Scenarios

| ID | Quality Attribute | Stimulus | Environment | Response | Measure (Target vs. Actual) |
|---|---|---|---|---|---|
| **QA1** | Offline Continuity | Branch executes 5,000 POS sales while Head Office is unreachable | `branch-pos` operating disconnected (72h simulation) with embedded H2 file DB; reconnects to `head-office` + PostgreSQL 16 | All sales commit locally with `OutboxOperationEntity` rows; upon reconnect `SyncWorkerService` drains batches idempotently | **Target:** `< 300s`, 0 lost, 0 duplicated<br>**Actual:** `46.771s` (`106.9 ops/sec`), 0 lost, 0 duplicated |
| **QA2** | Convergence Under Chaos | 3 branches run sales, returns, stock counts, transfers, central price changes, and a recall across HQ disconnects | Multi-branch deployment (`BR-001`, `BR-002`, `BR-003`) syncing to `head-office` | `SyncReplayService` replays `BranchOperation` commands and runs `DeterministicConflictResolver` | **Target:** `stock == receipts - sales ± transfers ± adjustments`, 0 discrepancies<br>**Actual:** 6/6 batches converged exactly; 4 price variances logged |
| **QA3** | Checkout & Scan Latency | Cashier scans barcodes and completes 5-item FEFO checkouts | `branch-pos` running both with HQ online (background sync active) and HQ offline | Embedded H2 Unit of Work + `CachingVerificationPasswordEncoder` + `FefoPickingStrategy` complete locally | **Target:** 5-item `p95 < 300 ms`, scan `p95 < 50 ms`<br>**Actual:** Online `55.86 ms` / `8.68 ms`; Offline `21.44 ms` / `4.63 ms` |
| **QA4** | Clinical & Regulatory Safety | Attempt sale on expired batch, recalled batch post-sync, or `prescriptionOnly` medicine missing Rx fields | Live `branch-pos` counter API (`PosOperationService` + `FefoPickingStrategy` + `BatchState`) | `FefoPickingStrategy` excludes expired/recalled batches (`409`); `RxDetails.isComplete()` blocks incomplete Rx (`400`) | **Target:** `0` unsafe sales allowed<br>**Actual:** `0` expired, `0` post-recall, `0` incomplete-Rx sales |
| **QA5** | Low-Bandwidth & Resumable Sync | 800 outbox sales synced over a 256 kbps link with a mid-stream TCP cut after 400 ops | `branch-pos` throttled via `ThrottledTcpProxy` (`32,768 B/s`) with batch size `100` | `SyncWorkerService` commits batch acks atomically via `TransactionTemplate`; resume starts from unsynced ops (`logicalClock >= 401`) | **Target:** `< 60s`, acked ops not resent<br>**Actual:** `18.77s` total; only 4 batches (400 ops) sent on resume |
| **QA6** | Modifiability & Boundary Integrity | Developer adds a new picking strategy, hardware adapter, or controller | Build & CI pipeline (`mvn verify`) | `ArchitectureRulesTest` (ArchUnit `1.5.1`) validates zero Spring/JPA leakage into `shared-domain` and strict layering | **Target:** `0` ArchUnit rule violations<br>**Actual:** `0` violations across `head-office` & `branch-pos` (`32/32` tests pass) |

---

## 3. Mini-ATAM Analysis: Sensitivity Points & Trade-off Points

### Sensitivity Points
- **S1 — Outbox Batch Size (`pharmasync.branch.max-batch-size`):** Directly governs both HTTP payload size over constrained links (QA5) and number of database/network round-trips (QA1). Smaller batches minimize wasted retransmission on mid-stream drops; larger batches amortize HTTP/transaction overhead across 5,000+ operations.
- **S2 — Singleton Sync State Lock (`BranchSyncStateEntity` `findByIdForUpdate`):** Checkout concurrency and background sync both update `BranchSyncStateEntity`. Using pessimistic write locking in both `PosOperationService` and `SyncWorkerService` prevents lost updates on `nextLogicalClock` at the cost of brief transaction serialization during sync acknowledgement commits.
- **S3 — Stateless HTTP Basic Verification Cost:** Running BCrypt (`cost=10`) on every stateless REST request adds ~75 ms CPU per call, directly threatening QA3 (`< 50 ms` barcode scan) and QA1 throughput. `CachingVerificationPasswordEncoder` reduces repeated verification cost to `< 0.01 ms`.
- **S4 — JPA Client-Assigned UUID Persistence (`Persistable<UUID>`):** Implementing `Persistable<UUID>` on `ProcessedBranchOperationEntity` removes an extra `SELECT` per synced operation on PostgreSQL, cutting QA1 sync SQL round-trips significantly.

### Trade-off Points
- **T1 — Availability vs. Strict Global Stock Consistency (CAP):** Choosing AP (`ADR-001`) guarantees 72+ hour offline sales availability (QA1, QA3) at the expense of temporary stock skew, price variance, and rare post-recall sales prior to sync, which `DeterministicConflictResolver` reconciles deterministically via audit tables (`PriceVarianceRecordEntity`, `StockCountTaskEntity`, `RecallAuditEntryEntity`).
- **T2 — Resumability Granularity vs. Sync Throughput (`max-batch-size = 100–200`):** Committing acks per 100-op batch guarantees at most 100 ops need retransmission after a socket failure over 256 kbps (QA5), trading off slightly more HTTP round-trips compared to sending all 5,000 ops in one monolithic payload (which would fail completely if dropped at 90%).
- **T3 — Embedded Edge H2 vs. External Branch Database (`ADR-002`):** Embedding file-backed H2 inside `branch-pos` eliminates an external DB container per branch (keeping Docker Compose well under 8 GB RAM and checkout latency at `21.44 ms` p95) in exchange for single-process JVM ownership of the branch DB file (`AUTO_SERVER=FALSE`).
