# PharmaSync: Offline-First Inventory and Point of Sale for Pharmacy Chains

Multi-module **Java 21 / Spring Boot 4.0.10** Software Architecture & Design Patterns capstone project implementing offline-first CAP-Availability branch POS operations, deterministic HQ conflict reconciliation, and 7 core GoF/architectural patterns.

## Modules
- [shared-domain](file:///d:/Downloads/Shaon/pharmasync/shared-domain/pom.xml): Pure Java 21 domain library (zero Spring/JPA dependencies, enforced by ArchUnit) containing Composite (`PackUnit`), State (`BatchState`), Command (`OperationCommand`/`BranchOperation`), Strategy (`BatchPickingStrategy`/`ConflictResolutionStrategy`), Hardware Ports (`BarcodeScannerPort`/`ReceiptPrinterPort`), and Sync wire DTOs.
- [head-office](file:///d:/Downloads/Shaon/pharmasync/head-office/pom.xml): Central Spring Boot service (PostgreSQL 16, port `8080`) providing medicine catalogue & regional pricing, Observer-driven branch sync alerts, batch recalls, inter-branch transfers, 30-day velocity reordering, idempotent sync replay, RFC 9457 `ProblemDetail`, OpenAPI/Swagger UI, ECS JSON logs + OpenTelemetry tracing, and Thymeleaf HQ Dashboard.
- [branch-pos](file:///d:/Downloads/Shaon/pharmasync/branch-pos/pom.xml): Offline-first branch POS service (embedded file-backed H2 in PostgreSQL mode, port `8081`) with FEFO picking, strict Rx-only validation, transactional Outbox + Unit of Work, scheduled `RestClient` sync with exponential backoff, mock barcode/printer adapters, and Thymeleaf POS Counter UI.

---

## One-Command Startup (Docker Compose)

> Requires Docker Desktop / Docker Engine (stack stays well within 8 GB RAM: `postgres` 512 MB, `head-office` 1024 MB, `branch-pos` 768 MB).

1. Create `.env` from [.env.example](file:///d:/Downloads/Shaon/pharmasync/.env.example):
   ```bash
   cp .env.example .env
   ```
2. Start PostgreSQL 16, Head Office (`8080`), and Branch POS 1 (`8081`):
   ```bash
   docker compose up --build
   ```
   To also launch the optional second branch (`BR-002` on port `8082`):
   ```bash
   docker compose --profile branch-pos-2 up --build
   ```

### Primary Single Entry Point
Open **[http://localhost:3000](http://localhost:3000/)** (**PharmaSync Control Hub**) for live Online/Offline status badges and one-click access to Head Office, Branch POS, Swagger API Docs, and Readiness Probes.

### Service URLs & Demo Credentials (`.env.example`)
| Service | URL | Swagger UI | Health Probe | Username / Password (from `.env.example`) |
|---|---|---|---|---|
| **Portal Control Hub** | `http://localhost:3000/` | — | `/status/hq`, `/status/branch` | No login required |
| **Head Office** | `http://localhost:8080/` | `http://localhost:8080/swagger-ui.html` | `http://localhost:8080/actuator/health/readiness` | `HQ_ADMIN_USERNAME` (`hq_admin`) / `HQ_ADMIN_PASSWORD` (`change_me_hq_admin_password`) |
| **Branch POS 1 (`BR-001`)** | `http://localhost:8081/` | `http://localhost:8081/swagger-ui.html` | `http://localhost:8081/actuator/health/readiness` | `BRANCH_STAFF_USERNAME` (`pharmacist`) / `BRANCH_STAFF_PASSWORD` (`change_me_staff_password`) |
| **Branch POS 2 (`BR-002`, optional)** | `http://localhost:8082/` | `http://localhost:8082/swagger-ui.html` | `http://localhost:8082/actuator/health/readiness` | `BRANCH_STAFF_USERNAME` (`pharmacist`) / `BRANCH_STAFF_PASSWORD` (`change_me_staff_password`) |

*(Branch-to-HQ sync endpoints `/api/v1/sync/**` authenticate per branch device using `BRANCH_01_USERNAME` / `BRANCH_01_PASSWORD` and `BRANCH_02_USERNAME` / `BRANCH_02_PASSWORD`.)*

---

## Running Tests & Quality Attribute Benchmarks

```powershell
# Unit tests, @WebMvcTest slices, ArchUnit rules, and Testcontainers PostgreSQL 16 integration test
mvn verify

# Full live QA1-QA5 suite (5,000-sale offline continuity, 3-branch chaos convergence,
# online/offline checkout latency, safety guards, and 256 kbps resumable sync)
powershell -ExecutionPolicy Bypass -File scripts/qa/run-all-qa.ps1
```

Optional k6 checkout load script (for environments with `k6` installed): [scripts/qa/checkout-load.js](file:///d:/Downloads/Shaon/pharmasync/scripts/qa/checkout-load.js).

---

## Architecture & Capstone Documentation
- **C4 Diagrams:** [docs/c4-diagrams.md](file:///d:/Downloads/Shaon/pharmasync/docs/c4-diagrams.md)
- **Architecture Decision Records (ADRs):**
  - [ADR-001: Offline-First AP & Operation Log](file:///d:/Downloads/Shaon/pharmasync/docs/adrs/ADR-001-offline-first-ap-and-operation-log.md)
  - [ADR-002: Embedded H2 Branch vs. PostgreSQL HQ & `shared-domain`](file:///d:/Downloads/Shaon/pharmasync/docs/adrs/ADR-002-embedded-h2-branch-vs-postgres-hq.md)
  - [ADR-003: Deterministic Conflict Resolution](file:///d:/Downloads/Shaon/pharmasync/docs/adrs/ADR-003-deterministic-conflict-resolution.md)
  - [ADR-004: FEFO & State-Machine Safety](file:///d:/Downloads/Shaon/pharmasync/docs/adrs/ADR-004-fefo-and-state-machine-safety.md)
- **Quality Attribute Utility Tree & ATAM:** [docs/utility-tree-atam.md](file:///d:/Downloads/Shaon/pharmasync/docs/utility-tree-atam.md)
- **Design Pattern Justification:** [docs/pattern-justification.md](file:///d:/Downloads/Shaon/pharmasync/docs/pattern-justification.md)
- **QA1–QA5 Evidence Report:** [docs/evidence-report.md](file:///d:/Downloads/Shaon/pharmasync/docs/evidence-report.md)
- **AI Usage & Verification Log:** [docs/ai-usage-log.md](file:///d:/Downloads/Shaon/pharmasync/docs/ai-usage-log.md)
- **Live Defense & Walkthrough Guide:** [docs/live-defense-guide.md](file:///d:/Downloads/Shaon/pharmasync/docs/live-defense-guide.md)
