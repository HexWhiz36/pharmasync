# ADR-003: Deterministic Conflict Resolution Strategy for Offline Anomalies

- **Status:** Accepted
- **Date:** 2026-12-12
- **Requirements Addressed:** FR5 (Deterministic Conflict Rules), FR7 (Recall Audit), QA2

## Context
Because branches accept sales while disconnected from Head Office (CAP Availability), three unavoidable real-world anomalies can occur before a branch completes its next sync:
1. HQ changes a medicine's regional price (`PriceChangedEvent`), and an offline branch sells stock at the cached older price.
2. Concurrent inter-branch transfers or physical shrinkage cause an incoming branch deduction to push HQ's batch quantity below zero.
3. HQ issues a batch recall (`RecallIssuedEvent`) while a branch is offline, and the branch sells units from that batch before receiving the recall delta (`occurredAt > recalledAt`).

Rejecting already-dispensed physical sales at sync time would corrupt the financial ledger and hide real inventory discrepancies.

## Options Considered
1. **Reject Conflicting Sync Operations (HTTP 409):** Force manual pharmacist intervention before sync can proceed.
   - *Rejected:* Blocks the entire FIFO outbox queue behind one conflict and causes HQ inventory to diverge permanently from physical shelf reality.
2. **Silent Overwrite / Zero-Clamp:** Clamp negative stock to `0` and ignore stale-price or post-recall sales.
   - *Rejected:* Masks shrinkage, breaks accounting parity, and violates pharmacy recall traceability.
3. **Accept-and-Flag via Deterministic Conflict Strategy (Selected):** Implement `ConflictResolutionStrategy` (`DeterministicConflictResolver` in `shared-domain`) so HQ accepts every valid completed branch operation and deterministically emits structured audit artifacts.

## Decision
`SyncReplayService` invokes `DeterministicConflictResolver.resolve(ConflictContext)` for every non-duplicate operation:
1. **Stale Price (`ConflictType.PRICE_VARIANCE`):** Sale stands; persists `PriceVarianceRecordEntity` recording `soldPrice`, `centralPrice`, and `varianceAmount`.
2. **Negative Post-Sync Stock (`ConflictType.NEGATIVE_STOCK`):** Operation is accepted; persists an `OPEN` `StockCountTaskEntity` for physical reconciliation.
3. **Post-Recall Sale (`ConflictType.POST_RECALL_SALE`):** When `type == SALE && state == RECALLED && occurredAt.isAfter(recalledAt)`, persists `RecallAuditEntryEntity` surfaced in `GET /api/v1/recalls/report` and the HQ Dashboard.

## Consequences
- **Positive:** Outbox sync never deadlocks on business anomalies; all branches and HQ converge to identical stock counts; compliance and QA teams receive actionable audit trails.
- **Negative / Trade-offs:** Negative stock can temporarily appear on HQ batches until a physical `STOCK_COUNT` operation resolves the `StockCountTaskEntity`.

## Measured Evidence
- **QA2 ([evidence-report.md](../evidence-report.md#32-qa2--convergence--chaos-run-qa2_convergence_chaostxt)):** Across 3 branches under random disconnects, price updates, transfers, and recalls, all 6 tracked batches converged to **0 discrepancy** while HQ logged **4** `PriceVarianceRecordEntity` entries for offline stale-price sales.
- **Unit & Integration Tests:** `DeterministicConflictResolverTest` and `HeadOfficeApplicationTests` verify all three deterministic rules.
