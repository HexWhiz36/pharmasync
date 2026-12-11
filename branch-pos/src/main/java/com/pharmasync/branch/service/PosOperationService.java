package com.pharmasync.branch.service;

import com.pharmasync.branch.config.BranchProperties;
import com.pharmasync.branch.domain.BranchSyncStateEntity;
import com.pharmasync.branch.domain.LocalBatchEntity;
import com.pharmasync.branch.domain.LocalMedicineEntity;
import com.pharmasync.branch.domain.OutboxOperationEntity;
import com.pharmasync.branch.domain.ReceiptRecordEntity;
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
import com.pharmasync.branch.repository.BranchSyncStateRepository;
import com.pharmasync.branch.repository.LocalBatchRepository;
import com.pharmasync.branch.repository.LocalMedicineRepository;
import com.pharmasync.branch.repository.OutboxOperationRepository;
import com.pharmasync.branch.repository.ReceiptRecordRepository;
import com.pharmasync.domain.batch.BatchAllocation;
import com.pharmasync.domain.batch.BatchPickingStrategy;
import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.domain.batch.StockBatch;
import com.pharmasync.domain.catalogue.PackHierarchy;
import com.pharmasync.domain.hardware.BarcodeScannerPort;
import com.pharmasync.domain.hardware.ReceiptDocument;
import com.pharmasync.domain.hardware.ReceiptLine;
import com.pharmasync.domain.hardware.ReceiptPrinterPort;
import com.pharmasync.domain.hardware.ScannedBarcode;
import com.pharmasync.domain.sync.BranchOperation;
import com.pharmasync.domain.sync.MissingPrescriptionException;
import com.pharmasync.domain.sync.OperationType;
import com.pharmasync.domain.sync.RxDetails;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PosOperationService {

    private final LocalMedicineRepository medicineRepository;
    private final LocalBatchRepository batchRepository;
    private final OutboxOperationRepository outboxRepository;
    private final BranchSyncStateRepository syncStateRepository;
    private final ReceiptRecordRepository receiptRepository;
    private final BatchPickingStrategy pickingStrategy;
    private final BarcodeScannerPort barcodeScanner;
    private final ReceiptPrinterPort receiptPrinter;
    private final BranchProperties branchProperties;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public PosOperationService(
            LocalMedicineRepository medicineRepository,
            LocalBatchRepository batchRepository,
            OutboxOperationRepository outboxRepository,
            BranchSyncStateRepository syncStateRepository,
            ReceiptRecordRepository receiptRepository,
            BatchPickingStrategy pickingStrategy,
            BarcodeScannerPort barcodeScanner,
            ReceiptPrinterPort receiptPrinter,
            BranchProperties branchProperties,
            MeterRegistry meterRegistry,
            Clock clock
    ) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.outboxRepository = outboxRepository;
        this.syncStateRepository = syncStateRepository;
        this.receiptRepository = receiptRepository;
        this.pickingStrategy = pickingStrategy;
        this.barcodeScanner = barcodeScanner;
        this.receiptPrinter = receiptPrinter;
        this.branchProperties = branchProperties;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    /**
     * Unit of Work boundary: validates Rx, applies Composite pack conversion, runs FEFO Strategy,
     * updates batch stock, inserts Outbox operations, and prints/saves receipt atomically.
     */
    @Transactional
    public PosSaleResponse recordSale(PosSaleRequest request) {
        return recordCheckout(new PosCheckoutRequest(List.of(request)));
    }

    /**
     * Unit of Work boundary: processes 1..N line items (e.g. 5-item checkout), validates Rx,
     * applies Composite pack conversion, runs FEFO Strategy, updates batch stock, inserts Outbox
     * operations, and prints/saves receipt atomically.
     */
    @Transactional
    public PosSaleResponse recordCheckout(PosCheckoutRequest checkoutRequest) {
        BranchSyncStateEntity syncState = lockOrCreateSyncState();
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock);

        List<BatchAllocation> allAllocations = new ArrayList<>();
        List<UUID> outboxOpIds = new ArrayList<>();
        List<ReceiptLine> receiptLines = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int totalBaseUnitsSold = 0;
        String patientName = null;

        for (PosSaleRequest request : checkoutRequest.items()) {
            LocalMedicineEntity medicine = medicineRepository.findById(request.medicineId())
                    .orElseThrow(() -> new BranchResourceNotFoundException("Medicine not found: " + request.medicineId()));

            RxDetails rxDetails = new RxDetails(request.prescriberRegNo(), request.patientName(), request.prescriptionDate());
            if (medicine.isPrescriptionOnly() && !rxDetails.isComplete()) {
                throw new MissingPrescriptionException(
                        "Prescription-only medicine '" + medicine.getBrandName()
                                + "' requires prescriberRegNo, patientName, and prescriptionDate");
            }
            if (patientName == null && rxDetails.patientName() != null && !rxDetails.patientName().isBlank()) {
                patientName = rxDetails.patientName();
            }

            PackHierarchy hierarchy = medicine.toPackHierarchy();
            int baseUnitsRequested = hierarchy.toBaseUnits(request.packTier(), request.quantity());
            totalBaseUnitsSold += baseUnitsRequested;

            List<LocalBatchEntity> localBatches = batchRepository.findByMedicineId(medicine.getId());
            Map<UUID, LocalBatchEntity> batchById = localBatches.stream()
                    .collect(Collectors.toMap(LocalBatchEntity::getId, b -> b));
            List<StockBatch> domainBatches = localBatches.stream().map(LocalBatchEntity::toDomain).toList();

            List<BatchAllocation> allocations = pickingStrategy.allocate(domainBatches, baseUnitsRequested, today);
            allAllocations.addAll(allocations);

            for (BatchAllocation allocation : allocations) {
                LocalBatchEntity batch = batchById.get(allocation.batchId());
                batch.setQuantityOnHand(batch.getQuantityOnHand() - allocation.allocatedQuantity());
                batchRepository.save(batch);

                long logicalClock = syncState.incrementAndGetLogicalClock();
                UUID opId = UUID.randomUUID();
                RxDetails persistedRx = rxDetails.isComplete() ? rxDetails : null;
                BranchOperation command = new BranchOperation(
                        opId, logicalClock, OperationType.SALE, batch.getId(),
                        -allocation.allocatedQuantity(), medicine.getUnitPrice(), now, persistedRx);

                outboxRepository.save(new OutboxOperationEntity(
                        command.opId(),
                        command.logicalClock(),
                        command.type(),
                        medicine.getId(),
                        command.batchId(),
                        command.qtyDelta(),
                        command.unitPrice(),
                        command.occurredAt(),
                        command.rxDetails()
                ));
                outboxOpIds.add(opId);

                BigDecimal lineTotal = medicine.getUnitPrice().multiply(BigDecimal.valueOf(allocation.allocatedQuantity()));
                totalAmount = totalAmount.add(lineTotal);
                receiptLines.add(new ReceiptLine(
                        medicine.getBrandName() + " (" + medicine.getStrength() + ")",
                        batch.getBatchNumber(),
                        allocation.allocatedQuantity(),
                        hierarchy.baseUnit().name(),
                        medicine.getUnitPrice(),
                        lineTotal
                ));
            }
        }

        syncStateRepository.save(syncState);

        String receiptNumber = "RCPT-" + branchProperties.getBranchId() + "-"
                + syncState.getNextLogicalClock() + "-" + UUID.randomUUID().toString().substring(0, 6);
        ReceiptDocument document = new ReceiptDocument(
                receiptNumber,
                branchProperties.getBranchId(),
                branchProperties.getBranchName(),
                now,
                receiptLines,
                totalAmount,
                patientName
        );
        String printedText = receiptPrinter.printReceipt(document);
        receiptRepository.save(new ReceiptRecordEntity(
                UUID.randomUUID(), receiptNumber, now, totalAmount, patientName, printedText));

        meterRegistry.counter("pharmasync.branch.sales.completed").increment();
        return new PosSaleResponse(receiptNumber, totalBaseUnitsSold, totalAmount, allAllocations, outboxOpIds, printedText);
    }

    @Transactional
    public OutboxOperationResponse recordReturn(PosReturnRequest request) {
        LocalBatchEntity batch = batchRepository.findById(request.batchId())
                .orElseThrow(() -> new BranchResourceNotFoundException("Batch not found: " + request.batchId()));

        batch.setQuantityOnHand(batch.getQuantityOnHand() + request.quantity());
        batchRepository.save(batch);
        return appendOutboxOperation(batch.getMedicine(), batch.getId(), OperationType.RETURN, request.quantity());
    }

    @Transactional
    public OutboxOperationResponse recordReceive(PosReceiveRequest request) {
        LocalMedicineEntity medicine = medicineRepository.findById(request.medicineId())
                .orElseThrow(() -> new BranchResourceNotFoundException("Medicine not found: " + request.medicineId()));

        UUID batchId = request.batchId() != null ? request.batchId() : UUID.randomUUID();
        LocalBatchEntity batch = batchRepository.findById(batchId)
                .orElseGet(() -> new LocalBatchEntity(
                        batchId, medicine, request.batchNumber().trim(),
                        request.expiryDate(), BatchState.ACTIVE, 0));

        batch.setQuantityOnHand(batch.getQuantityOnHand() + request.quantity());
        batchRepository.save(batch);
        return appendOutboxOperation(medicine, batch.getId(), OperationType.RECEIVE, request.quantity());
    }

    @Transactional
    public OutboxOperationResponse recordStockCount(PosStockCountRequest request) {
        LocalBatchEntity batch = batchRepository.findById(request.batchId())
                .orElseThrow(() -> new BranchResourceNotFoundException("Batch not found: " + request.batchId()));

        int delta = request.countedQuantity() - batch.getQuantityOnHand();
        batch.setQuantityOnHand(request.countedQuantity());
        batchRepository.save(batch);
        return appendOutboxOperation(batch.getMedicine(), batch.getId(), OperationType.STOCK_COUNT, delta);
    }

    @Transactional
    public OutboxOperationResponse recordTransferDispatch(PosTransferRequest request) {
        LocalBatchEntity batch = batchRepository.findById(request.batchId())
                .orElseThrow(() -> new BranchResourceNotFoundException("Batch not found: " + request.batchId()));
        if (!batch.getState().canSell() || batch.getQuantityOnHand() < request.quantity()) {
            throw new IllegalArgumentException("Insufficient sellable stock for transfer dispatch");
        }
        batch.setQuantityOnHand(batch.getQuantityOnHand() - request.quantity());
        batchRepository.save(batch);
        return appendOutboxOperation(batch.getMedicine(), batch.getId(), OperationType.TRANSFER_DISPATCH, -request.quantity());
    }

    @Transactional
    public OutboxOperationResponse recordTransferReceive(PosTransferRequest request) {
        LocalBatchEntity batch = batchRepository.findById(request.batchId())
                .orElseThrow(() -> new BranchResourceNotFoundException("Batch not found: " + request.batchId()));
        batch.setQuantityOnHand(batch.getQuantityOnHand() + request.quantity());
        batchRepository.save(batch);
        return appendOutboxOperation(batch.getMedicine(), batch.getId(), OperationType.TRANSFER_RECEIVE, request.quantity());
    }

    private OutboxOperationResponse appendOutboxOperation(
            LocalMedicineEntity medicine,
            UUID batchId,
            OperationType type,
            int qtyDelta
    ) {
        BranchSyncStateEntity syncState = lockOrCreateSyncState();
        long logicalClock = syncState.incrementAndGetLogicalClock();
        Instant now = clock.instant();
        BranchOperation command = new BranchOperation(
                UUID.randomUUID(), logicalClock, type, batchId,
                qtyDelta, medicine.getUnitPrice(), now, null);

        OutboxOperationEntity saved = outboxRepository.save(new OutboxOperationEntity(
                command.opId(), command.logicalClock(), command.type(),
                medicine.getId(), command.batchId(), command.qtyDelta(),
                command.unitPrice(), command.occurredAt(), null));
        syncStateRepository.save(syncState);
        return toOutboxResponse(saved);
    }

    public ScannedBarcode scanBarcode(String rawBarcode) {
        return barcodeScanner.scan(rawBarcode);
    }

    @Transactional(readOnly = true)
    public Page<LocalMedicineResponse> listCatalogue(Pageable pageable) {
        return medicineRepository.findByActiveTrue(pageable).map(m -> new LocalMedicineResponse(
                m.getId(), m.getSku(), m.getGenericName(), m.getBrandName(),
                m.getStrength(), m.getDosageForm(), m.getUnitsPerStrip(),
                m.getStripsPerBox(), m.isPrescriptionOnly(), m.getUnitPrice()));
    }

    @Transactional(readOnly = true)
    public Page<LocalBatchResponse> listBatches(Pageable pageable) {
        return batchRepository.findAllWithMedicine(pageable).map(this::toBatchResponse);
    }

    @Transactional(readOnly = true)
    public Page<LocalBatchResponse> listExpiringBatches(int days, Pageable pageable) {
        LocalDate cutoff = LocalDate.now(clock).plusDays(days > 0 ? days : 90);
        return batchRepository.findExpiringBatches(cutoff, pageable).map(this::toBatchResponse);
    }

    @Transactional(readOnly = true)
    public Page<OutboxOperationResponse> listOutbox(Pageable pageable) {
        return outboxRepository.findAllByOrderByLogicalClockDesc(pageable).map(this::toOutboxResponse);
    }

    @Transactional(readOnly = true)
    public Page<ReceiptResponse> listReceipts(Pageable pageable) {
        return receiptRepository.findAllByOrderByIssuedAtDesc(pageable).map(r -> new ReceiptResponse(
                r.getId(), r.getReceiptNumber(), r.getIssuedAt(),
                r.getTotalAmount(), r.getPatientName(), r.getPrintedText()));
    }

    private BranchSyncStateEntity lockOrCreateSyncState() {
        return syncStateRepository.findByIdForUpdate(BranchSyncStateEntity.SINGLETON_ID)
                .orElseGet(() -> syncStateRepository.save(new BranchSyncStateEntity()));
    }

    private LocalBatchResponse toBatchResponse(LocalBatchEntity b) {
        return new LocalBatchResponse(
                b.getId(),
                b.getMedicine().getId(),
                b.getMedicine().getSku(),
                b.getMedicine().getBrandName(),
                b.getBatchNumber(),
                b.getExpiryDate(),
                b.getState(),
                b.getQuantityOnHand(),
                b.getRecalledAt()
        );
    }

    private OutboxOperationResponse toOutboxResponse(OutboxOperationEntity o) {
        return new OutboxOperationResponse(
                o.getOpId(), o.getLogicalClock(), o.getType(), o.getMedicineId(),
                o.getBatchId(), o.getQtyDelta(), o.getUnitPrice(), o.getOccurredAt(),
                o.isSynced(), o.getSyncedAt(), o.getSyncAttempts(), o.getLastError());
    }
}
