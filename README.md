# PharmaSync: Offline-First Inventory & Point of Sale for Pharmacy Chains

Multi-module Java 21 / Spring Boot 4.0.10 capstone project demonstrating offline-first CAP-Availability branch POS operations, deterministic HQ conflict reconciliation, and 7 classic GoF/architectural patterns.

## Modules
- `shared-domain`: Pure Java 21 domain library (no Spring/JPA dependencies) implementing Composite (`PackUnit`), State (`BatchState`), Command (`OperationCommand`/`BranchOperation`), Strategy (`BatchPickingStrategy`/`ConflictResolutionStrategy`), and Hardware Ports (`BarcodeScannerPort`/`ReceiptPrinterPort`).
- `head-office`: Central Spring Boot service (PostgreSQL 16, port `8080`) with catalogue & regional pricing, Observer-driven sync alerts, batch recalls, branch transfers, 30-day velocity reordering, idempotent sync replay, RFC 9457 ProblemDetail, OpenAPI (`/swagger-ui.html`), and Thymeleaf HQ Dashboard (`/`).
- `branch-pos`: Offline-first Spring Boot POS service (file-backed H2 in PostgreSQL compatibility mode, port `8081`) with FEFO picking, prescription enforcement, transactional Outbox + Unit of Work, scheduled `RestClient` sync with exponential backoff, mock hardware adapters, and Thymeleaf POS Counter UI (`/`).

## Quick Start (Docker Compose)
1. Copy `.env.example` to `.env` and fill in passwords:
   ```bash
   cp .env.example .env
   ```
2. Start PostgreSQL, Head Office, and Branch POS:
   ```bash
   docker compose up --build
   ```
   Optional second branch:
   ```bash
   docker compose --profile branch-pos-2 up --build
   ```
3. Access:
   - Head Office Dashboard: `http://localhost:8080/` (Swagger: `/swagger-ui.html`)
   - Branch POS Counter: `http://localhost:8081/` (Swagger: `/swagger-ui.html`)

## Build & Verify
```bash
mvn test
mvn verify
```
