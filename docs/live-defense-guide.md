# PharmaSync Live Defense & Walkthrough Guide (C12)

A plain-English 15-minute presentation script and live-modification cheat sheet.

---

## 1. 15-Minute Defense Walkthrough Script

### Minute 0–3: The Problem & Why "Offline-First" Matters
- **Pitch:** A pharmacy chain cannot stop selling medicine at the counter just because the internet drops. If Head Office is unreachable for 3 days (72+ hours), cashiers still need to scan barcodes, check expiry dates, enforce prescriptions, print receipts, and stay accurate when the network comes back.
- **Key Architectural Choice (`ADR-001`):** Instead of waiting for Head Office approval on every sale (**CP**), each branch runs independently with its own local embedded database (**AP — Availability over strict real-time consistency**).
- **How Sync Avoids Overwriting Data:** When a branch makes a sale, it does **not** just overwrite a number like "remaining stock = 42". Instead, it writes an immutable event (a **Command** in an append-only **Outbox** table) saying *"Operation #101: Sold 4 tablets from Batch A at 1.20"*. When internet returns, these numbered operations replay safely at Head Office without duplicates or lost sales.

### Minute 3–6: System Architecture (`docs/c4-diagrams.md`)
- Show **C4 Container Diagram**:
  - `head-office` (Port `8080`, PostgreSQL 16): central catalogue, regional prices, batch recalls, transfers, 30-day velocity reordering, and the HQ Web Dashboard.
  - `branch-pos` (Port `8081`, embedded H2 database): offline counter UI/API, FEFO batch picker, mock barcode scanner & receipt printer, and a background sync worker.
  - `shared-domain`: pure Java rules shared by both apps (verified by ArchUnit to have zero Spring/database dependencies).

### Minute 6–10: Live Demo Flow
1. Start the system: `docker compose up --build` (after copying `.env.example` to `.env`).
2. Open **Branch POS Counter** (`http://localhost:8081/`) and **Head Office Dashboard** (`http://localhost:8080/`).
3. **Demo 1 — Safety & Composite Packs:**
   - Try selling a prescription-only medicine (`Moxacil`) without a prescriber registration number -> strictly blocked (`Prescription Required`).
   - Fill in prescriber registration, patient name, and date, and sell `1 Strip` (= 10 capsules) -> succeeds, prints mock receipt, and picks earliest-expiry batch automatically (**FEFO**).
4. **Demo 2 — Offline Continuity & Sync:**
   - Stop `head-office` (`docker compose stop head-office`), make 2 more sales on `branch-pos` -> **Pending Outbox Ops** increases, counter keeps working normally.
   - Start `head-office` (`docker compose start head-office`) -> click **Sync Now** (or wait 15s) -> pending ops drop to `0`, HQ Dashboard updates stock and sync timestamp.
5. **Demo 3 — Recall Propagation:**
   - Issue a recall on HQ (`POST /api/v1/recalls`), sync `branch-pos` -> local batch badge turns `RECALLED` and subsequent sales are immediately blocked.

### Minute 10–13: Design Patterns & Quality Evidence
- Briefly highlight the 7 patterns in `docs/pattern-justification.md` (especially **Strategy** for FEFO & conflict rules, **State** for `BatchState`, **Composite** for Box/Strip/Tablet, **Unit of Work** for atomic stock + Outbox save, and **Adapter** for hardware isolation).
- Show measured proof in `docs/evidence-report.md`:
  - **QA1:** 5,000 offline sales synced in **46.771s** (`106.9 ops/sec`), 0 lost/duplicated.
  - **QA2:** 3-branch chaos run with transfers, disconnects, price change, and recall converged with **0 stock discrepancies**.
  - **QA3:** 5-item checkout `p95` = **55.86 ms online / 21.44 ms offline** (target `< 300 ms`).
  - **QA5:** 800 sales over a **256 kbps** throttled link cut mid-stream resumed without resending already-acknowledged operations (`18.77s` total).

### Minute 13–15: Q&A & Trade-offs (`docs/utility-tree-atam.md`)
- Explain our main trade-off (`ADR-003`): because branches sell while offline, a branch might sell at an old price or sell a batch that HQ just recalled 10 minutes earlier. Instead of rejecting already-handed-over sales at sync time, `DeterministicConflictResolver` accepts the sale and automatically creates a **Price Variance** record, **Stock Count Task**, or **Recall Audit** alert for HQ managers.

---

## 2. Live Code Modification Cheat Sheet (For Instructor Requests)

| Instructor Request | Exact File(s) to Open & Edit | What to Change |
|---|---|---|
| **1. Add a new picking strategy (e.g., FIFO instead of FEFO)** | 1. Create `FifoPickingStrategy.java` in `shared-domain/src/main/java/com/pharmasync/domain/batch/` implementing `BatchPickingStrategy`<br>2. Wire it in `branch-pos/src/main/java/com/pharmasync/branch/config/BranchDomainConfig.java` (`batchPickingStrategy()` bean) | Implement `allocate(...)` sorting by `batchNumber` / insertion order instead of `expiryDate`, and return `new FefoPickingStrategy()` vs `new FifoPickingStrategy()` in `BranchDomainConfig` (or switch via a property). |
| **2. Change the 90-day expiry warning window (e.g., to 60 or 120 days)** | 1. `head-office/src/main/resources/application.yml` (`pharmasync.hq.inventory.expiring-within-days: 90`)<br>2. `head-office/src/main/java/com/pharmasync/hq/controller/DashboardUiController.java` (line `listExpiringBatches(90, ...)` -> pass `null` or new value)<br>3. `branch-pos/src/main/java/com/pharmasync/branch/controller/PosController.java` (`@RequestParam(defaultValue = "90") int days`) | Change `90` to the requested day count; `HqInventoryProperties` validates `@Min(1)` automatically. |
| **3. Add a new deterministic conflict rule (e.g., flag unusually large single-sale quantity)** | 1. `shared-domain/src/main/java/com/pharmasync/domain/sync/ConflictType.java`<br>2. `shared-domain/src/main/java/com/pharmasync/domain/sync/DeterministicConflictResolver.java`<br>3. `head-office/src/main/java/com/pharmasync/hq/service/SyncReplayService.java` (`persistConflictSideEffect`) | Add the enum value to `ConflictType`, add the condition inside `DeterministicConflictResolver.resolve(...)`, and handle persistence/logging in `SyncReplayService`. |
| **4. Swap the mock receipt printer or barcode scanner for a real driver** | 1. `branch-pos/src/main/java/com/pharmasync/branch/infrastructure/adapter/MockReceiptPrinterAdapter.java`<br>2. `branch-pos/src/main/java/com/pharmasync/branch/infrastructure/adapter/MockBarcodeScannerAdapter.java` | Create a new `@Component` implementing `ReceiptPrinterPort` or `BarcodeScannerPort` **inside package `com.pharmasync.branch.infrastructure.adapter`** (ArchUnit `ArchitectureRulesTest` requires all adapters to live there). |
| **5. Change reorder lead time or safety stock days** | `head-office/src/main/resources/application.yml` (`pharmasync.hq.inventory.default-safety-stock-days` and `default-lead-time-days`) | Update YAML values; `ReorderingService` reads them dynamically from `HqInventoryProperties`. |
| **6. Adjust offline sync batch size or retry interval** | `.env` / `docker-compose.yml` (`BRANCH_SYNC_INTERVAL_MS`, `BRANCH_SYNC_BATCH_SIZE`) or `branch-pos/src/main/resources/application.yml` | Update `BRANCH_SYNC_BATCH_SIZE` (default `100`) or `BRANCH_SYNC_INTERVAL_MS` (default `15000`). |
