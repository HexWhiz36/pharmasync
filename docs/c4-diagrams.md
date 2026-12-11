# PharmaSync C4 Architecture Diagrams

All diagrams below reflect the exact modules, packages, classes, ports, and data stores implemented in this repository.

---

## 1. C4 Level 1 — System Context Diagram

```mermaid
flowchart LR
    Staff["Branch Pharmacist / Cashier\n(POS Counter Staff)"]
    Admin["Head Office Operations Admin\n(HQ Inventory & QA Manager)"]

    subgraph PharmaSync["PharmaSync Platform"]
        BranchNode["PharmaSync Branch POS\n(Offline-First Counter Node)"]
        HQNode["PharmaSync Head Office\n(Central Inventory, Sync & Dashboard)"]
    end

    Scanner["Barcode Scanner Hardware\n(via BarcodeScannerPort)"]
    Printer["Thermal Receipt Printer\n(via ReceiptPrinterPort)"]

    Staff -->|"Processes sales, returns, stock receives & counts\n(Thymeleaf UI / REST API)"| BranchNode
    Admin -->|"Manages catalogue, prices, recalls, transfers & reorders\n(Thymeleaf Dashboard / REST API)"| HQNode
    BranchNode -->|"Reads scanned SKU|Batch\n(Adapter)"| Scanner
    BranchNode -->|"Prints formatted receipts\n(Adapter)"| Printer
    BranchNode <-->|"Resumable idempotent Outbox sync\n& HQ delta pull (HTTPS/HTTP Basic)"| HQNode
```

---

## 2. C4 Level 2 — Container Diagram

```mermaid
flowchart TD
    Staff["Branch Staff\n(Browser / POS Client)"]
    Admin["HQ Admin\n(Browser / API Client)"]

    subgraph BranchContainer["Branch POS Container (Port 8081 / 8082)"]
        BranchApp["branch-pos Spring Boot 4.0.10 App\n(Thymeleaf UI, POS REST API,\nScheduled SyncWorkerService)"]
        BranchDB[("Embedded H2 File DB\nMODE=PostgreSQL\n/data/branch-pos")]
        SharedLibB["shared-domain JAR\n(Pure Java 21 Patterns & Sync DTOs)"]
    end

    subgraph HQContainer["Head Office Container (Port 8080)"]
        HQApp["head-office Spring Boot 4.0.10 App\n(Thymeleaf Dashboard, HQ REST API,\nSyncReplayService, Observer Events)"]
        HQDB[("PostgreSQL 16 Container\npostgres:16-alpine\nPort 5432")]
        SharedLibHQ["shared-domain JAR\n(Pure Java 21 Patterns & Sync DTOs)"]
    end

    Staff -->|"HTTP Basic / Form Login\nGET /pos, POST /api/v1/pos/*"| BranchApp
    Admin -->|"HTTP Basic / Form Login\nGET /, /api/v1/*"| HQApp

    BranchApp -->|"JPA / JDBC (@Transactional Unit of Work)"| BranchDB
    BranchApp -.->|"uses domain logic & DTOs"| SharedLibB

    BranchApp -->|"RestClient POST /api/v1/sync/batches\n(ROLE_BRANCH_DEVICE, traceId/spanId propagation)"| HQApp

    HQApp -->|"JPA / JDBC"| HQDB
    HQApp -.->|"uses domain logic & DTOs"| SharedLibHQ
```

---

## 3. C4 Level 3 — Component Diagram: `head-office`

```mermaid
flowchart TB
    subgraph SecurityLayer["Security & Error Handling (com.pharmasync.hq.config & controller)"]
        SecHQ["SecurityConfig\n(Stateless /api/** + Form/Basic UI)"]
        ErrHQ["GlobalExceptionHandler\n(RFC 9457 ProblemDetail)"]
    end

    subgraph WebLayer["Web & REST Controllers (com.pharmasync.hq.controller)"]
        CatCtrl["CatalogueController\n(/api/v1/catalogue)"]
        BatchCtrl["BatchController\n(/api/v1/batches)"]
        RecallCtrl["RecallController\n(/api/v1/recalls)"]
        TransCtrl["TransferController\n(/api/v1/transfers)"]
        SyncCtrl["SyncController\n(/api/v1/sync/batches)"]
        RepCtrl["ReportController\n(/api/v1/prescriptions, reordering, conflicts, dashboard)"]
        DashUI["DashboardUiController\n(/, /dashboard -> dashboard.html)"]
    end

    subgraph ServiceLayer["Application Services & Observer (com.pharmasync.hq.service)"]
        CatSvc["CatalogueService"]
        BatchSvc["BatchService"]
        RecallSvc["RecallService"]
        TransSvc["TransferService"]
        SyncSvc["SyncReplayService\n(DeterministicConflictResolver + OperationCommand)"]
        ReorderSvc["ReorderingService\n(30d velocity + lead time + safety stock)"]
        RepSvc["ReportService"]
        ClockSvc["HqClockService"]
        EvtListener["HqDomainEventListener\n(Observer: PriceChangedEvent, RecallIssuedEvent)"]
    end

    subgraph RepoLayer["Persistence (com.pharmasync.hq.repository -> PostgreSQL 16)"]
        Repos["MedicineRepository, RegionalPriceRepository, HqBatchRepository,\nBranchRepository, ProcessedBranchOperationRepository,\nPriceVarianceRecordRepository, StockCountTaskRepository,\nRecallRepository, RecallAuditEntryRepository,\nPrescriptionRegisterRepository, BranchTransferRepository,\nBranchSyncOutboxAlertRepository, HqClockSequenceRepository"]
    end

    SecHQ --> WebLayer
    CatCtrl --> CatSvc
    BatchCtrl --> BatchSvc
    RecallCtrl --> RecallSvc
    TransCtrl --> TransSvc
    SyncCtrl --> SyncSvc
    RepCtrl --> RepSvc
    RepCtrl --> ReorderSvc
    DashUI --> RepSvc
    DashUI --> BatchSvc
    DashUI --> RecallSvc
    DashUI --> ReorderSvc

    CatSvc -->|"publishes PriceChangedEvent"| EvtListener
    RecallSvc -->|"publishes RecallIssuedEvent"| EvtListener

    CatSvc --> ClockSvc
    BatchSvc --> ClockSvc
    RecallSvc --> ClockSvc
    TransSvc --> ClockSvc
    SyncSvc --> ClockSvc

    CatSvc --> Repos
    BatchSvc --> Repos
    RecallSvc --> Repos
    TransSvc --> Repos
    SyncSvc --> Repos
    ReorderSvc --> Repos
    RepSvc --> Repos
    EvtListener --> Repos
```

---

## 4. C4 Level 3 — Component Diagram: `branch-pos`

```mermaid
flowchart TB
    subgraph BranchSec["Security & Error Handling (com.pharmasync.branch.config & controller)"]
        SecB["SecurityConfig\n(ROLE_BRANCH_STAFF + CachingVerificationPasswordEncoder)"]
        ErrB["GlobalExceptionHandler\n(RFC 9457 ProblemDetail)"]
    end

    subgraph BranchWeb["Web & REST Controllers (com.pharmasync.branch.controller)"]
        PosCtrl["PosController\n(/api/v1/pos/sales, checkouts, returns,\nreceive, stock-counts, transfers, scan, sync)"]
        PosUI["PosUiController\n(/, /pos -> pos.html)"]
    end

    subgraph BranchServices["Services & Unit of Work (com.pharmasync.branch.service)"]
        PosSvc["PosOperationService\n(@Transactional: FefoPickingStrategy,\nPackHierarchy, Rx Check, Outbox Insert)"]
        SyncWorker["SyncWorkerService\n(@Scheduled RestClient + Exponential Backoff,\nTransactionTemplate batch ack persistence)"]
        BootSvc["BranchBootstrapService"]
    end

    subgraph Adapters["Infrastructure Adapters (com.pharmasync.branch.infrastructure.adapter)"]
        ScanAdp["MockBarcodeScannerAdapter\n(implements BarcodeScannerPort)"]
        PrintAdp["MockReceiptPrinterAdapter\n(implements ReceiptPrinterPort)"]
    end

    subgraph BranchRepos["Persistence (com.pharmasync.branch.repository -> Embedded H2)"]
        BRepos["LocalMedicineRepository, LocalBatchRepository,\nOutboxOperationRepository, BranchSyncStateRepository,\nReceiptRecordRepository, LocalIncomingTransferRepository"]
    end

    BranchSec --> BranchWeb
    PosCtrl --> PosSvc
    PosCtrl --> SyncWorker
    PosUI --> PosSvc
    PosUI --> SyncWorker

    PosSvc --> ScanAdp
    PosSvc --> PrintAdp
    PosSvc --> BRepos
    SyncWorker --> BRepos
    BootSvc --> BRepos
    SyncWorker -->|"HTTPS/HTTP Basic POST /api/v1/sync/batches"| HQ["head-office SyncController"]
```
