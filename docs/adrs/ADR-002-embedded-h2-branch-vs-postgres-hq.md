# ADR-002: Embedded H2 (PostgreSQL Mode) on Branch POS vs. PostgreSQL 16 at Head Office & Pure `shared-domain`

- **Status:** Accepted
- **Date:** 2026-12-12
- **Requirements Addressed:** C1 (Multi-Module Architecture), C5 (Testability & ArchUnit), FR3, QA3

## Context
PharmaSync deploys two distinct runtime topologies:
1. A central `head-office` server handling multi-branch concurrent sync streams, complex reporting queries, and durable central records.
2. Edge `branch-pos` nodes running on pharmacy counter hardware with zero external DB server dependency, strict memory ceilings (< 8 GB total Compose stack), and `< 300 ms` p95 checkout latency.

At the same time, domain rules (FEFO picking, batch state transitions, composite pack conversion, and conflict resolution) must execute identically at both edge and center without duplicating code or dragging Spring Web/JPA frameworks into pure business logic.

## Options Considered
1. **Shared PostgreSQL Server for Both HQ and Branches:**
   - *Rejected:* Branches lose offline autonomy when WAN or external DB containers fail, and running separate Postgres instances per branch adds unnecessary RAM overhead on edge hardware.
2. **Duplicate Domain Classes Across `head-office` and `branch-pos`:**
   - *Rejected:* Causes drift between branch FEFO/state rules and HQ conflict replay rules.
3. **Polyglot Persistence + Pure Java `shared-domain` Library (Selected):**
   - `head-office` uses PostgreSQL 16 (`postgres:16-alpine`).
   - `branch-pos` uses embedded file-backed H2 in PostgreSQL compatibility mode (`jdbc:h2:file:...;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE`).
   - `shared-domain` is a framework-free Java 21 library enforced by ArchUnit (`ArchitectureRulesTest`).

## Decision
- Keep `shared-domain` strictly free of `org.springframework.*`, `jakarta.persistence.*`, and `jakarta.servlet.*` dependencies, verified automatically in CI by `ArchitectureRulesTest.sharedDomainMustNotDependOnSpringOrJpa`.
- Use PostgreSQL 16 in `head-office` (verified with Testcontainers `HeadOfficePostgresTest`) and embedded file-backed H2 in `branch-pos` (persisted to Docker volume `/data`).
- Configure `docker-compose.yml` memory limits (`postgres`: 512m, `head-office`: 1024m, `branch-pos`: 768m) to stay well within an 8 GB RAM host budget.

## Consequences
- **Positive:** Zero-network embedded persistence on `branch-pos` yields low checkout latency and full crash persistence across restarts; `shared-domain` unit tests execute in ~2.5s without Spring context startup.
- **Negative / Trade-offs:** H2 embedded mode requires careful pessimistic lock ordering (`findByIdForUpdate` on `BranchSyncStateEntity`) when background sync and checkout threads run concurrently (resolved in `SyncWorkerService`).

## Measured Evidence
- **QA3 ([evidence-report.md](../evidence-report.md#33-qa3--checkout-speed-qa3_checkout_speedtxt)):** Embedded H2 achieved **21.44 ms p95** (offline) and **55.86 ms p95** (online) for 5-item checkouts, and **4.63–8.68 ms p95** for barcode scans.
- **Testcontainers & ArchUnit:** `HeadOfficePostgresTest` (PostgreSQL 16) and both `ArchitectureRulesTest` suites pass in `mvn verify`.
