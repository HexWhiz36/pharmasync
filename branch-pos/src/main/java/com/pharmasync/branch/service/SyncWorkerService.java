package com.pharmasync.branch.service;

import com.pharmasync.branch.config.BranchProperties;
import com.pharmasync.branch.domain.BranchSyncStateEntity;
import com.pharmasync.branch.domain.LocalBatchEntity;
import com.pharmasync.branch.domain.LocalIncomingTransferEntity;
import com.pharmasync.branch.domain.LocalMedicineEntity;
import com.pharmasync.branch.domain.OutboxOperationEntity;
import com.pharmasync.branch.dto.SyncStatusResponse;
import com.pharmasync.branch.repository.BranchSyncStateRepository;
import com.pharmasync.branch.repository.LocalBatchRepository;
import com.pharmasync.branch.repository.LocalIncomingTransferRepository;
import com.pharmasync.branch.repository.LocalMedicineRepository;
import com.pharmasync.branch.repository.OutboxOperationRepository;
import com.pharmasync.domain.sync.dto.CatalogueSyncItem;
import com.pharmasync.domain.sync.dto.OperationAck;
import com.pharmasync.domain.sync.dto.OperationPayload;
import com.pharmasync.domain.sync.dto.RecallSyncItem;
import com.pharmasync.domain.sync.dto.SyncBatchRequest;
import com.pharmasync.domain.sync.dto.SyncBatchResponse;
import com.pharmasync.domain.sync.dto.TransferSyncItem;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SyncWorkerService {

    private static final Logger log = LoggerFactory.getLogger(SyncWorkerService.class);

    private final RestClient hqRestClient;
    private final BranchProperties properties;
    private final OutboxOperationRepository outboxRepository;
    private final BranchSyncStateRepository syncStateRepository;
    private final LocalMedicineRepository medicineRepository;
    private final LocalBatchRepository batchRepository;
    private final LocalIncomingTransferRepository transferRepository;
    private final TransactionTemplate transactionTemplate;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public SyncWorkerService(
            RestClient hqRestClient,
            BranchProperties properties,
            OutboxOperationRepository outboxRepository,
            BranchSyncStateRepository syncStateRepository,
            LocalMedicineRepository medicineRepository,
            LocalBatchRepository batchRepository,
            LocalIncomingTransferRepository transferRepository,
            TransactionTemplate transactionTemplate,
            MeterRegistry meterRegistry,
            Clock clock
    ) {
        this.hqRestClient = hqRestClient;
        this.properties = properties;
        this.outboxRepository = outboxRepository;
        this.syncStateRepository = syncStateRepository;
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.transferRepository = transferRepository;
        this.transactionTemplate = transactionTemplate;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${pharmasync.branch.sync-interval-ms:15000}")
    public void scheduledSync() {
        if (!properties.isSyncEnabled()) {
            return;
        }
        syncNow();
    }

    public SyncStatusResponse syncNow() {
        BranchSyncStateEntity state = syncStateRepository.findById(BranchSyncStateEntity.SINGLETON_ID)
                .orElseGet(() -> syncStateRepository.save(new BranchSyncStateEntity()));

        boolean firstPass = true;
        while (true) {
            List<OutboxOperationEntity> pending = outboxRepository.findBySyncedFalseOrderByLogicalClockAsc(
                    PageRequest.of(0, properties.getMaxBatchSize()));

            if (!firstPass && pending.isEmpty()) {
                break;
            }
            firstPass = false;

            long currentDeltaClock = syncStateRepository.findById(BranchSyncStateEntity.SINGLETON_ID)
                    .map(BranchSyncStateEntity::getLastHqDeltaClock)
                    .orElse(state.getLastHqDeltaClock());

            List<OperationPayload> payloads = pending.stream()
                    .map(OutboxOperationEntity::toPayload)
                    .toList();

            SyncBatchRequest request = new SyncBatchRequest(
                    properties.getBranchId(),
                    currentDeltaClock,
                    payloads
            );

            try {
                SyncBatchResponse response = sendWithExponentialBackoff(request);
                transactionTemplate.executeWithoutResult(status -> applySyncResponse(pending, response));
                meterRegistry.counter("pharmasync.branch.sync.success").increment();
                if (pending.size() < properties.getMaxBatchSize()) {
                    break;
                }
            } catch (Exception ex) {
                transactionTemplate.executeWithoutResult(status -> recordSyncFailure(pending, ex.getMessage()));
                meterRegistry.counter("pharmasync.branch.sync.failure").increment();
                log.warn("HQ sync unavailable for branch {} (remaining offline, {} pending ops): {}",
                        properties.getBranchId(), outboxRepository.countBySyncedFalse(), ex.getMessage());
                break;
            }
        }

        return getSyncStatus();
    }

    private SyncBatchResponse sendWithExponentialBackoff(SyncBatchRequest request) {
        String credentials = properties.getSyncUsername() + ":" + properties.getSyncPassword();
        String basicAuth = "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));

        long backoffMs = properties.getInitialBackoffMs();
        RuntimeException lastException = null;

        for (int attempt = 1; attempt <= properties.getMaxRetries(); attempt++) {
            try {
                return hqRestClient.post()
                        .uri("/api/v1/sync/batches")
                        .header("Authorization", basicAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(SyncBatchResponse.class);
            } catch (RuntimeException ex) {
                lastException = ex;
                if (attempt < properties.getMaxRetries()) {
                    try {
                        Thread.sleep(Math.min(backoffMs, properties.getMaxBackoffMs()));
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw ex;
                    }
                    backoffMs = Math.min(backoffMs * 2, properties.getMaxBackoffMs());
                }
            }
        }
        throw lastException != null ? lastException : new IllegalStateException("Sync failed without exception");
    }

    protected void applySyncResponse(List<OutboxOperationEntity> sentOps, SyncBatchResponse response) {
        Instant now = clock.instant();
        // Acquire pessimistic lock on singleton sync state first to prevent lost updates on nextLogicalClock
        BranchSyncStateEntity state = syncStateRepository.findByIdForUpdate(BranchSyncStateEntity.SINGLETON_ID)
                .orElseGet(BranchSyncStateEntity::new);

        Map<UUID, OutboxOperationEntity> sentMap = sentOps.stream()
                .collect(Collectors.toMap(OutboxOperationEntity::getOpId, o -> o));

        if (response.operationAcks() != null) {
            for (OperationAck ack : response.operationAcks()) {
                OutboxOperationEntity op = sentMap.get(ack.opId());
                if (op != null && ack.accepted()) {
                    op.setSynced(true);
                    op.setSyncedAt(now);
                    op.setSyncAttempts(op.getSyncAttempts() + 1);
                    op.setLastError(null);
                    outboxRepository.save(op);
                }
            }
        }

        if (response.catalogueUpdates() != null) {
            for (CatalogueSyncItem item : response.catalogueUpdates()) {
                LocalMedicineEntity med = medicineRepository.findById(item.medicineId())
                        .orElseGet(() -> new LocalMedicineEntity(
                                item.medicineId(), item.sku(), item.genericName(), item.brandName(),
                                item.strength(), item.form(), item.unitsPerStrip(), item.stripsPerBox(),
                                item.prescriptionOnly(), item.unitPrice(), item.active()));
                med.setSku(item.sku());
                med.setGenericName(item.genericName());
                med.setBrandName(item.brandName());
                med.setStrength(item.strength());
                med.setDosageForm(item.form());
                med.setUnitsPerStrip(item.unitsPerStrip());
                med.setStripsPerBox(item.stripsPerBox());
                med.setPrescriptionOnly(item.prescriptionOnly());
                med.setUnitPrice(item.unitPrice());
                med.setActive(item.active());
                medicineRepository.save(med);
            }
        }

        if (response.recallUpdates() != null) {
            for (RecallSyncItem recall : response.recallUpdates()) {
                batchRepository.findById(recall.batchId()).ifPresent(b -> {
                    b.markRecalled(recall.recalledAt());
                    batchRepository.save(b);
                });
                List<LocalBatchEntity> matching = batchRepository.findByMedicineIdAndBatchNumber(
                        recall.medicineId(), recall.batchNumber());
                for (LocalBatchEntity b : matching) {
                    b.markRecalled(recall.recalledAt());
                    batchRepository.save(b);
                }
            }
        }

        if (response.incomingTransfers() != null) {
            for (TransferSyncItem t : response.incomingTransfers()) {
                LocalIncomingTransferEntity entity = transferRepository.findById(t.transferId())
                        .orElseGet(() -> new LocalIncomingTransferEntity(
                                t.transferId(), t.sourceBranchId(), t.targetBranchId(),
                                t.batchId(), t.medicineId(), t.dispatchedQty(),
                                t.status(), t.dispatchedAt()));
                entity.setStatus(t.status());
                transferRepository.save(entity);
            }
        }

        state.setLastAckedLogicalClock(Math.max(state.getLastAckedLogicalClock(), response.acknowledgedLogicalClock()));
        state.setLastHqDeltaClock(Math.max(state.getLastHqDeltaClock(), response.latestHqDeltaClock()));
        state.setLastSyncSuccessAt(now);
        state.setLastSyncAttemptAt(now);
        state.setLastSyncError(null);
        syncStateRepository.save(state);
    }

    protected void recordSyncFailure(List<OutboxOperationEntity> pending, String errorMessage) {
        Instant now = clock.instant();
        BranchSyncStateEntity state = syncStateRepository.findByIdForUpdate(BranchSyncStateEntity.SINGLETON_ID)
                .orElseGet(BranchSyncStateEntity::new);
        String truncated = errorMessage != null && errorMessage.length() > 480
                ? errorMessage.substring(0, 480) : errorMessage;
        for (OutboxOperationEntity op : pending) {
            op.setSyncAttempts(op.getSyncAttempts() + 1);
            op.setLastError(truncated);
            outboxRepository.save(op);
        }
        state.setLastSyncAttemptAt(now);
        state.setLastSyncError(truncated);
        syncStateRepository.save(state);
    }

    public SyncStatusResponse getSyncStatus() {
        return transactionTemplate.execute(tx -> {
            BranchSyncStateEntity state = syncStateRepository.findById(BranchSyncStateEntity.SINGLETON_ID)
                    .orElseGet(BranchSyncStateEntity::new);
            return new SyncStatusResponse(
                    properties.getBranchId(),
                    properties.getBranchName(),
                    outboxRepository.countBySyncedFalse(),
                    state.getNextLogicalClock(),
                    state.getLastAckedLogicalClock(),
                    state.getLastHqDeltaClock(),
                    state.getLastSyncSuccessAt(),
                    state.getLastSyncAttemptAt(),
                    state.getLastSyncError()
            );
        });
    }
}
