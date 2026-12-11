package com.pharmasync.branch.controller;

import com.pharmasync.branch.dto.BarcodeScanRequest;
import com.pharmasync.branch.dto.LocalBatchResponse;
import com.pharmasync.branch.dto.LocalMedicineResponse;
import com.pharmasync.branch.dto.OutboxOperationResponse;
import com.pharmasync.branch.dto.PosCheckoutRequest;
import com.pharmasync.branch.dto.PosReceiveRequest;
import com.pharmasync.branch.dto.PosReturnRequest;
import com.pharmasync.branch.dto.PosSaleRequest;
import com.pharmasync.branch.dto.PosSaleResponse;
import com.pharmasync.branch.dto.PosStockCountRequest;
import com.pharmasync.branch.dto.PosTransferRequest;
import com.pharmasync.branch.dto.ReceiptResponse;
import com.pharmasync.branch.dto.SyncStatusResponse;
import com.pharmasync.branch.service.PosOperationService;
import com.pharmasync.branch.service.SyncWorkerService;
import com.pharmasync.domain.hardware.ScannedBarcode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pos")
@Tag(name = "Branch POS", description = "Offline-first POS counter sales, returns, receiving, stock counts, and sync")
public class PosController {

    private final PosOperationService posService;
    private final SyncWorkerService syncWorkerService;

    public PosController(PosOperationService posService, SyncWorkerService syncWorkerService) {
        this.posService = posService;
        this.syncWorkerService = syncWorkerService;
    }

    @GetMapping("/catalogue")
    @Operation(summary = "List local synced medicine catalogue (paginated)")
    public Page<LocalMedicineResponse> listCatalogue(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return posService.listCatalogue(pageable);
    }

    @GetMapping("/batches")
    @Operation(summary = "List local stock batches (paginated)")
    public Page<LocalBatchResponse> listBatches(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return posService.listBatches(pageable);
    }

    @GetMapping("/batches/expiring")
    @Operation(summary = "List local batches expiring within N days (default 90)")
    public Page<LocalBatchResponse> listExpiringBatches(
            @RequestParam(defaultValue = "90") int days,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        return posService.listExpiringBatches(days, pageable);
    }

    @GetMapping("/outbox")
    @Operation(summary = "List append-only outbox operation log (paginated)")
    public Page<OutboxOperationResponse> listOutbox(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return posService.listOutbox(pageable);
    }

    @GetMapping("/receipts")
    @Operation(summary = "List printed POS receipts (paginated)")
    public Page<ReceiptResponse> listReceipts(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return posService.listReceipts(pageable);
    }

    @PostMapping("/scan")
    @Operation(summary = "Parse barcode using BarcodeScannerPort adapter")
    public ScannedBarcode scan(@Valid @RequestBody BarcodeScanRequest request) {
        return posService.scanBarcode(request.rawBarcode());
    }

    @PostMapping("/sales")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record offline-safe FEFO sale with prescription enforcement and outbox logging")
    public PosSaleResponse sell(@Valid @RequestBody PosSaleRequest request) {
        return posService.recordSale(request);
    }

    @PostMapping("/checkouts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record multi-item offline-safe FEFO checkout in a single receipt and unit of work")
    public PosSaleResponse checkout(@Valid @RequestBody PosCheckoutRequest request) {
        return posService.recordCheckout(request);
    }

    @PostMapping("/returns")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record customer return and append to outbox")
    public OutboxOperationResponse recordReturn(@Valid @RequestBody PosReturnRequest request) {
        return posService.recordReturn(request);
    }

    @PostMapping("/receive")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Receive stock into local batch and append to outbox")
    public OutboxOperationResponse receiveStock(@Valid @RequestBody PosReceiveRequest request) {
        return posService.recordReceive(request);
    }

    @PostMapping("/stock-counts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record physical stock count adjustment and append to outbox")
    public OutboxOperationResponse stockCount(@Valid @RequestBody PosStockCountRequest request) {
        return posService.recordStockCount(request);
    }

    @PostMapping("/transfers/dispatch")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record branch transfer dispatch and append TRANSFER_DISPATCH to outbox")
    public OutboxOperationResponse transferDispatch(@Valid @RequestBody PosTransferRequest request) {
        return posService.recordTransferDispatch(request);
    }

    @PostMapping("/transfers/receive")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record branch transfer receipt and append TRANSFER_RECEIVE to outbox")
    public OutboxOperationResponse transferReceive(@Valid @RequestBody PosTransferRequest request) {
        return posService.recordTransferReceive(request);
    }

    @GetMapping("/sync/status")
    @Operation(summary = "Get current branch offline outbox and HQ sync status")
    public SyncStatusResponse syncStatus() {
        return syncWorkerService.getSyncStatus();
    }

    @PostMapping("/sync/trigger")
    @Operation(summary = "Trigger immediate sync with Head Office")
    public SyncStatusResponse triggerSync() {
        return syncWorkerService.syncNow();
    }
}
