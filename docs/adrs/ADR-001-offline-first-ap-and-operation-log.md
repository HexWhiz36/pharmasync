# ADR-001: Offline-First AP Design with Append-Only Operation Log & Logical Clocks

- **Status:** Accepted
- **Date:** 2026-12-12
- **Requirements Addressed:** FR3 (72+ Hour Offline Operations), FR4 (Idempotent Resumable Sync), QA1, QA5

## Context
Pharmacy branches frequently experience unreliable broadband links and intermittent WAN outages lasting up to 72 hours. During an outage, point-of-sale counters must continue ringing up sales, issuing printed receipts, accepting returns, and receiving local deliveries without blocking on Head Office availability.

If branches synchronized by pushing mutable current-row state (`batch.quantityOnHand = 42`), concurrent offline mutations across multiple branches or mid-sync network drops would silently overwrite each other and lose audit history.

## Options Considered
1. **CP Synchronous Distributed Transactions / 2PC:** Require Head Office confirmation before committing any branch sale.
   - *Rejected:* Violates FR3; any WAN partition halts counter checkouts.
2. **State-Based Row-Overwrite Replication:** Periodically upload `local_batches` rows with `lastModifiedAt` timestamps and overwrite HQ rows (Last-Write-Wins).
   - *Rejected:* Loses intermediate sales velocity, cannot preserve prescription register rows (`PrescriptionRegisterEntity`), and drops concurrent deltas from inter-branch transfers or offline sales.
3. **AP Event/Operation-Log Outbox with Monotonic Logical Clocks (Selected):** Record every local stock mutation as an immutable `BranchOperation` command (`opId` UUID + monotonic `logicalClock`) in an append-only outbox table (`OutboxOperationEntity`), committed atomically with the local stock change, and replay idempotently at HQ.

## Decision
- Every branch maintains a singleton `BranchSyncStateEntity` (`nextLogicalClock`, `lastAckedLogicalClock`, `lastHqDeltaClock`) locked pessimistically (`findByIdForUpdate`) during mutations and sync acknowledgement.
- `PosOperationService` updates `LocalBatchEntity` and inserts `OutboxOperationEntity` inside one `@Transactional` Unit of Work boundary.
- `SyncWorkerService` pushes unsynced `OperationPayload` batches via Spring `RestClient` with exponential backoff (`initialBackoffMs` -> `maxBackoffMs`) and persists acknowledgements per batch via `TransactionTemplate`.
- `head-office` (`SyncReplayService`) deduplicates every incoming operation by `opId` in `ProcessedBranchOperationEntity` (`Persistable<UUID>`) and returns acknowledged logical clocks plus downstream deltas (`CatalogueSyncItem`, `RecallSyncItem`, `TransferSyncItem`) newer than `lastKnownDeltaClock`.

## Consequences
- **Positive:** 100% counter availability offline; zero lost sales; idempotent retries prevent double-counting even when connections drop mid-batch; full audit trail for prescription register and 30-day reordering velocity.
- **Negative / Trade-offs:** Temporary divergence between branch and HQ stock while offline; requires deterministic conflict reconciliation (`ADR-003`) upon reconnection.

## Measured Evidence
- **QA1 ([evidence-report.md](../evidence-report.md#31-qa1--offline-continuity-qa1_offline_continuitytxt)):** 5,000 offline sales recorded with HQ down synced in **46.771s** (`106.9 ops/sec`), **0 lost** and **0 duplicated**.
- **QA5 ([evidence-report.md](../evidence-report.md#35-qa5--low-bandwidth--resumable-sync-qa5_low_bandwidth_resumabletxt)):** Deliberate TCP cut at batch 5 over a **256 kbps** link preserved 400 acked operations; resume transferred only the remaining 4 batches (`18.77s` total).
