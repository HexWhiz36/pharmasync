# ADR-004: FEFO Picking Strategy & Batch State-Machine Safety Enforcement

- **Status:** Accepted
- **Date:** 2026-12-12
- **Requirements Addressed:** FR2 (FEFO & Expiry Guard), FR7 (Recall Blocking), FR8 (Prescription Enforcement), QA4

## Context
Dispensing expired or recalled pharmaceuticals poses direct patient safety and regulatory risks, and dispensing `prescriptionOnly` medicines without prescriber/patient records violates pharmacy compliance. Furthermore, pharmacies must minimize 90-day expiry write-offs by automatically picking stock closest to expiry without requiring cashiers to manually choose batch numbers.

## Options Considered
1. **UI-Only Validation & Manual Batch Selection:** Rely on HTML form hints and cashier judgment.
   - *Rejected:* Easily bypassed via direct API calls, offline stale screens, or human error under rush-hour pressure.
2. **Mutable String Status Flags (`"ACTIVE"`, `"RECALLED"`) with Ad-Hoc `if` Checks:**
   - *Rejected:* Allows illegal lifecycle transitions (e.g., reactivating an `EXPIRED` or `RECALLED` batch) and scatters safety checks across controllers.
3. **Domain-Enforced State Machine + FEFO Strategy + Mandatory Rx Gate (Selected):** Centralize safety invariants inside `shared-domain` (`BatchState`, `StockBatch`, `FefoPickingStrategy`) and enforce Rx completeness in the transactional `PosOperationService`.

## Decision
- **State Pattern (`BatchState`):** Models `ACTIVE`, `QUARANTINED`, `EXPIRED`, and `RECALLED`. Only `ACTIVE.canSell()` returns `true`. `RECALLED` is terminal (zero outgoing transitions); `EXPIRED` can only transition to `RECALLED`. Illegal transitions throw `InvalidBatchStateTransitionException` (HTTP 400 `ProblemDetail`).
- **FEFO Strategy (`FefoPickingStrategy`):** Filters `StockBatch.canSellOn(asOfDate)` (requiring `state.canSell() && expiryDate > asOfDate && quantityOnHand > 0`), sorts ascending by `expiryDate` (tie-broken by `batchNumber`, `batchId`), and splits multi-batch allocations greedily or throws `InsufficientSellableStockException` (HTTP 409 `ProblemDetail`).
- **Prescription Gate (`RxDetails`):** `PosOperationService.recordCheckout()` checks `medicine.isPrescriptionOnly() && !rxDetails.isComplete()`, throwing `MissingPrescriptionException` (HTTP 400 `ProblemDetail`) before any stock mutation or outbox insert occurs.

## Consequences
- **Positive:** Safety rules cannot be bypassed by API callers or UI glitches; recalled batches downloaded via `SyncWorkerService` immediately block subsequent offline sales; multi-batch FEFO splits execute atomically in one receipt.
- **Negative / Trade-offs:** A branch that has not yet synced since HQ issued a recall will continue selling until its next sync (mitigated by `RecallAuditEntryEntity` post-recall audit in `ADR-003`).

## Measured Evidence
- **QA4 ([evidence-report.md](../evidence-report.md#34-qa4--safety-guards-qa4_safety_guardstxt)):** **0** expired batch sales (`HTTP 409`), **0** post-recall sales after branch sync (`HTTP 409`), **0** incomplete-Rx sales across all three missing-field permutations (`HTTP 400`), and `HTTP 201` when complete Rx metadata is supplied.
- **Domain Tests:** `BatchStateTest` and `FefoPickingStrategyTest` verify state transitions and FEFO ordering.
