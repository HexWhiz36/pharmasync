package com.pharmasync.hq.service;

import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.domain.sync.BranchOperation;
import com.pharmasync.domain.sync.ConflictContext;
import com.pharmasync.domain.sync.ConflictResolutionResult;
import com.pharmasync.domain.sync.ConflictResolutionStrategy;
import com.pharmasync.domain.sync.ConflictType;
import com.pharmasync.domain.sync.DetectedConflict;
import com.pharmasync.domain.sync.InventoryLedger;
import com.pharmasync.domain.sync.OperationType;
import com.pharmasync.domain.sync.RxDetails;
import com.pharmasync.domain.sync.dto.CatalogueSyncItem;
import com.pharmasync.domain.sync.dto.OperationAck;
import com.pharmasync.domain.sync.dto.OperationPayload;
import com.pharmasync.domain.sync.dto.RecallSyncItem;
import com.pharmasync.domain.sync.dto.SyncBatchRequest;
import com.pharmasync.domain.sync.dto.SyncBatchResponse;
import com.pharmasync.domain.sync.dto.TransferSyncItem;
import com.pharmasync.hq.config.HqSecurityProperties;
import com.pharmasync.hq.domain.BranchEntity;
import com.pharmasync.hq.domain.BranchTransferEntity;
import com.pharmasync.hq.domain.HqBatchEntity;
import com.pharmasync.hq.domain.MedicineEntity;
import com.pharmasync.hq.domain.PrescriptionRegisterEntity;
import com.pharmasync.hq.domain.PriceVarianceRecordEntity;
import com.pharmasync.hq.domain.ProcessedBranchOperationEntity;
import com.pharmasync.hq.domain.RecallAuditEntryEntity;
import com.pharmasync.hq.domain.RecallEntity;
import com.pharmasync.hq.domain.RegionalPriceEntity;
import com.pharmasync.hq.domain.StockCountTaskEntity;
import com.pharmasync.hq.repository.BranchRepository;
import com.pharmasync.hq.repository.BranchTransferRepository;
import com.pharmasync.hq.repository.HqBatchRepository;
import com.pharmasync.hq.repository.MedicineRepository;
import com.pharmasync.hq.repository.PrescriptionRegisterRepository;
import com.pharmasync.hq.repository.PriceVarianceRecordRepository;
import com.pharmasync.hq.repository.ProcessedBranchOperationRepository;
import com.pharmasync.hq.repository.RecallAuditEntryRepository;
import com.pharmasync.hq.repository.RecallRepository;
import com.pharmasync.hq.repository.RegionalPriceRepository;
import com.pharmasync.hq.repository.StockCountTaskRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SyncReplayService {

    private static final Logger log = LoggerFactory.getLogger(SyncReplayService.class);

    private final BranchRepository branchRepository;
    private final MedicineRepository medicineRepository;
    private final RegionalPriceRepository priceRepository;
    private final HqBatchRepository batchRepository;
    private final ProcessedBranchOperationRepository processedOpRepository;
    private final PriceVarianceRecordRepository priceVarianceRepository;
    private final StockCountTaskRepository stockCountTaskRepository;
    private final RecallRepository recallRepository;
    private final RecallAuditEntryRepository recallAuditRepository;
    private final PrescriptionRegisterRepository prescriptionRegisterRepository;
    private final BranchTransferRepository transferRepository;
    private final ConflictResolutionStrategy conflictResolver;
    private final HqSecurityProperties securityProperties;
    private final HqClockService clockService;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public SyncReplayService(
            BranchRepository branchRepository,
            MedicineRepository medicineRepository,
            RegionalPriceRepository priceRepository,
            HqBatchRepository batchRepository,
            ProcessedBranchOperationRepository processedOpRepository,
            PriceVarianceRecordRepository priceVarianceRepository,
            StockCountTaskRepository stockCountTaskRepository,
            RecallRepository recallRepository,
            RecallAuditEntryRepository recallAuditRepository,
            PrescriptionRegisterRepository prescriptionRegisterRepository,
            BranchTransferRepository transferRepository,
            ConflictResolutionStrategy conflictResolver,
            HqSecurityProperties securityProperties,
            HqClockService clockService,
            MeterRegistry meterRegistry,
            Clock clock
    ) {
        this.branchRepository = branchRepository;
        this.medicineRepository = medicineRepository;
        this.priceRepository = priceRepository;
        this.batchRepository = batchRepository;
        this.processedOpRepository = processedOpRepository;
        this.priceVarianceRepository = priceVarianceRepository;
        this.stockCountTaskRepository = stockCountTaskRepository;
        this.recallRepository = recallRepository;
        this.recallAuditRepository = recallAuditRepository;
        this.prescriptionRegisterRepository = prescriptionRegisterRepository;
        this.transferRepository = transferRepository;
        this.conflictResolver = conflictResolver;
        this.securityProperties = securityProperties;
        this.clockService = clockService;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    @Transactional
    public SyncBatchResponse processSyncBatch(String authenticatedUsername, SyncBatchRequest request) {
        verifyBranchIdentity(authenticatedUsername, request.branchId());

        BranchEntity branch = branchRepository.findById(request.branchId())
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found: " + request.branchId()));

        Instant now = clock.instant();
        List<OperationAck> acks = new ArrayList<>();
        long maxClock = branch.getLastAckedLogicalClock();

        List<OperationPayload> orderedOps = request.operations() == null
                ? List.of()
                : request.operations().stream()
                .sorted(Comparator.comparingLong(OperationPayload::logicalClock))
                .toList();

        for (OperationPayload payload : orderedOps) {
            if (processedOpRepository.existsById(payload.opId())) {
                acks.add(new OperationAck(payload.opId(), payload.logicalClock(), true, true, List.of("Duplicate opId")));
                maxClock = Math.max(maxClock, payload.logicalClock());
                continue;
            }

            BranchOperation command = payload.toCommand();
            OperationAck ack = applySingleOperation(branch, payload, command, now);
            acks.add(ack);
            maxClock = Math.max(maxClock, command.logicalClock());
        }

        branch.setLastSyncAt(now);
        branch.setLastAckedLogicalClock(maxClock);
        branchRepository.save(branch);

        long sinceClock = request.lastKnownDeltaClock();
        List<CatalogueSyncItem> catalogueUpdates = loadCatalogueDeltas(branch.getRegionCode(), sinceClock);
        List<RecallSyncItem> recallUpdates = loadRecallDeltas(sinceClock);
        List<TransferSyncItem> transferUpdates = loadTransferDeltas(branch.getBranchId(), sinceClock);
        long latestHqDeltaClock = clockService.currentClock();

        log.info("Synced branch {} ({} ops, {} catalogue deltas, {} recall deltas)",
                branch.getBranchId(), acks.size(), catalogueUpdates.size(), recallUpdates.size());

        return new SyncBatchResponse(
                branch.getBranchId(),
                maxClock,
                latestHqDeltaClock,
                acks,
                catalogueUpdates,
                recallUpdates,
                transferUpdates
        );
    }

    private OperationAck applySingleOperation(
            BranchEntity branch,
            OperationPayload payload,
            BranchOperation command,
            Instant now
    ) {
        HqBatchEntity batch = batchRepository.findById(command.batchId())
                .orElseGet(() -> {
                    if (command.type() == OperationType.RECEIVE || command.type() == OperationType.TRANSFER_RECEIVE) {
                        MedicineEntity med = medicineRepository.findById(payload.medicineId())
                                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found during sync: " + payload.medicineId()));
                        return batchRepository.save(new HqBatchEntity(
                                command.batchId(),
                                med,
                                branch,
                                "BR-" + command.batchId().toString().substring(0, 8),
                                LocalDate.now(clock).plusDays(365),
                                BatchState.ACTIVE,
                                0,
                                command.unitPrice(),
                                clockService.nextClock()
                        ));
                    }
                    throw new ResourceNotFoundException("Batch not found during sync: " + command.batchId());
                });

        int resultingQty = batch.getQuantityOnHand() + command.qtyDelta();

        // Execute Command pattern against JPA-backed InventoryLedger
        InventoryLedger ledger = new HqBatchInventoryLedger(batch);
        command.execute(ledger);
        batchRepository.save(batch);

        BigDecimal centralPrice = priceRepository
                .findByMedicineIdAndRegionCode(payload.medicineId(), branch.getRegionCode())
                .map(RegionalPriceEntity::getUnitPrice)
                .orElse(null);

        Optional<RecallEntity> recallOpt = recallRepository.findByBatchId(batch.getId());
        Instant recalledAt = recallOpt.map(RecallEntity::getRecalledAt).orElse(batch.getRecalledAt());

        ConflictContext context = new ConflictContext(
                command,
                centralPrice,
                resultingQty,
                batch.getState(),
                recalledAt
        );
        ConflictResolutionResult result = conflictResolver.resolve(context);

        List<String> summaries = new ArrayList<>();
        for (DetectedConflict conflict : result.conflicts()) {
            summaries.add(conflict.type() + ": " + conflict.summary());
            persistConflictSideEffect(branch, payload, command, conflict, recallOpt, now);
            meterRegistry.counter("pharmasync.conflicts.detected", "type", conflict.type().name()).increment();
        }

        if (command.type() == OperationType.SALE
                && command.rxDetails() != null
                && command.rxDetails().isComplete()
                && !prescriptionRegisterRepository.existsByOpId(command.opId())) {
            prescriptionRegisterRepository.save(new PrescriptionRegisterEntity(
                    UUID.randomUUID(),
                    command.opId(),
                    branch.getBranchId(),
                    payload.medicineId(),
                    command.batchId(),
                    Math.abs(command.qtyDelta()),
                    command.rxDetails().prescriberRegNo(),
                    command.rxDetails().patientName(),
                    command.rxDetails().prescriptionDate(),
                    command.occurredAt()
            ));
        }

        processedOpRepository.save(new ProcessedBranchOperationEntity(
                command.opId(),
                branch.getBranchId(),
                command.logicalClock(),
                command.type(),
                payload.medicineId(),
                command.batchId(),
                command.qtyDelta(),
                command.unitPrice(),
                command.occurredAt(),
                now,
                String.join("; ", summaries)
        ));

        meterRegistry.counter("pharmasync.sync.operations.processed", "type", command.type().name()).increment();
        return new OperationAck(command.opId(), command.logicalClock(), true, false, summaries);
    }

    private void persistConflictSideEffect(
            BranchEntity branch,
            OperationPayload payload,
            BranchOperation command,
            DetectedConflict conflict,
            Optional<RecallEntity> recallOpt,
            Instant now
    ) {
        if (conflict.type() == ConflictType.PRICE_VARIANCE && !priceVarianceRepository.existsByOpId(command.opId())) {
            BigDecimal variance = conflict.actualPrice().subtract(conflict.expectedPrice());
            priceVarianceRepository.save(new PriceVarianceRecordEntity(
                    UUID.randomUUID(),
                    command.opId(),
                    branch.getBranchId(),
                    payload.medicineId(),
                    command.batchId(),
                    conflict.actualPrice(),
                    conflict.expectedPrice(),
                    variance,
                    command.occurredAt(),
                    now
            ));
        } else if (conflict.type() == ConflictType.NEGATIVE_STOCK) {
            stockCountTaskRepository.save(new StockCountTaskEntity(
                    UUID.randomUUID(),
                    branch.getBranchId(),
                    command.batchId(),
                    payload.medicineId(),
                    command.opId(),
                    conflict.resultingStock(),
                    now
            ));
        } else if (conflict.type() == ConflictType.POST_RECALL_SALE
                && recallOpt.isPresent()
                && !recallAuditRepository.existsByOpId(command.opId())) {
            recallAuditRepository.save(new RecallAuditEntryEntity(
                    UUID.randomUUID(),
                    recallOpt.get().getId(),
                    command.opId(),
                    branch.getBranchId(),
                    command.batchId(),
                    Math.abs(command.qtyDelta()),
                    command.occurredAt(),
                    conflict.recalledAt(),
                    now
            ));
        }
    }

    private List<CatalogueSyncItem> loadCatalogueDeltas(String regionCode, long sinceClock) {
        List<MedicineEntity> updatedMedicines = medicineRepository.findByVersionClockGreaterThan(sinceClock);
        List<RegionalPriceEntity> updatedPrices = priceRepository.findByRegionCodeAndVersionClockGreaterThan(regionCode, sinceClock);

        Map<UUID, MedicineEntity> medicineMap = updatedMedicines.stream()
                .collect(Collectors.toMap(MedicineEntity::getId, m -> m));
        for (RegionalPriceEntity price : updatedPrices) {
            medicineMap.putIfAbsent(price.getMedicine().getId(), price.getMedicine());
        }
        if (medicineMap.isEmpty()) {
            return List.of();
        }

        Map<UUID, RegionalPriceEntity> regionPrices = priceRepository
                .findByMedicineIdInAndRegionCode(new ArrayList<>(medicineMap.keySet()), regionCode)
                .stream()
                .collect(Collectors.toMap(p -> p.getMedicine().getId(), p -> p));

        return medicineMap.values().stream()
                .map(med -> {
                    RegionalPriceEntity p = regionPrices.get(med.getId());
                    BigDecimal unitPrice = p != null ? p.getUnitPrice() : BigDecimal.ZERO;
                    long version = Math.max(med.getVersionClock(), p != null ? p.getVersionClock() : 0L);
                    return new CatalogueSyncItem(
                            med.getId(),
                            med.getSku(),
                            med.getGenericName(),
                            med.getBrandName(),
                            med.getStrength(),
                            med.getDosageForm(),
                            med.getUnitsPerStrip(),
                            med.getStripsPerBox(),
                            med.isPrescriptionOnly(),
                            regionCode,
                            unitPrice,
                            version,
                            med.isActive()
                    );
                })
                .toList();
    }

    private List<RecallSyncItem> loadRecallDeltas(long sinceClock) {
        return recallRepository.findByVersionClockGreaterThan(sinceClock).stream()
                .map(r -> new RecallSyncItem(
                        r.getId(),
                        r.getBatchId(),
                        r.getMedicineId(),
                        r.getBatchNumber(),
                        r.getRecalledAt(),
                        r.getReason(),
                        r.getVersionClock()
                ))
                .toList();
    }

    private List<TransferSyncItem> loadTransferDeltas(String branchId, long sinceClock) {
        List<BranchTransferEntity> transfers = transferRepository
                .findByTargetBranchIdAndVersionClockGreaterThan(branchId, sinceClock);
        return transfers.stream()
                .map(t -> new TransferSyncItem(
                        t.getId(),
                        t.getSourceBranchId(),
                        t.getTargetBranchId(),
                        t.getBatchId(),
                        t.getMedicineId(),
                        t.getDispatchedQty(),
                        t.getStatus().name(),
                        t.getDispatchedAt(),
                        t.getVersionClock()
                ))
                .toList();
    }

    private void verifyBranchIdentity(String username, String requestedBranchId) {
        boolean authorized = securityProperties.getBranches().stream()
                .anyMatch(b -> b.getUsername().equals(username) && b.getBranchId().equals(requestedBranchId));
        if (!authorized) {
            throw new AccessDeniedException(
                    "Branch device '" + username + "' is not authorized to sync branch '" + requestedBranchId + "'");
        }
    }

    private static class HqBatchInventoryLedger implements InventoryLedger {
        private final HqBatchEntity batch;

        private HqBatchInventoryLedger(HqBatchEntity batch) {
            this.batch = batch;
        }

        @Override
        public void recordSale(UUID opId, UUID batchId, int quantitySold, BigDecimal unitPrice, Instant occurredAt, RxDetails rxDetails) {
            batch.setQuantityOnHand(batch.getQuantityOnHand() - quantitySold);
        }

        @Override
        public void recordReturn(UUID opId, UUID batchId, int quantityReturned, BigDecimal unitPrice, Instant occurredAt) {
            batch.setQuantityOnHand(batch.getQuantityOnHand() + quantityReturned);
        }

        @Override
        public void recordReceive(UUID opId, UUID batchId, int quantityReceived, BigDecimal unitPrice, Instant occurredAt) {
            batch.setQuantityOnHand(batch.getQuantityOnHand() + quantityReceived);
        }

        @Override
        public void recordStockCount(UUID opId, UUID batchId, int qtyDelta, Instant occurredAt) {
            batch.setQuantityOnHand(batch.getQuantityOnHand() + qtyDelta);
        }

        @Override
        public void recordTransferDispatch(UUID opId, UUID batchId, int quantityDispatched, Instant occurredAt) {
            batch.setQuantityOnHand(batch.getQuantityOnHand() - quantityDispatched);
        }

        @Override
        public void recordTransferReceive(UUID opId, UUID batchId, int quantityReceived, Instant occurredAt) {
            batch.setQuantityOnHand(batch.getQuantityOnHand() + quantityReceived);
        }
    }
}
