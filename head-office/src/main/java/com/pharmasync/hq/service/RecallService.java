package com.pharmasync.hq.service;

import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.hq.domain.HqBatchEntity;
import com.pharmasync.hq.domain.RecallAuditEntryEntity;
import com.pharmasync.hq.domain.RecallEntity;
import com.pharmasync.hq.domain.RecallIssuedEvent;
import com.pharmasync.hq.dto.BranchRecallStockItem;
import com.pharmasync.hq.dto.IssueRecallRequest;
import com.pharmasync.hq.dto.RecallReportItem;
import com.pharmasync.hq.repository.HqBatchRepository;
import com.pharmasync.hq.repository.RecallAuditEntryRepository;
import com.pharmasync.hq.repository.RecallRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RecallService {

    private final HqBatchRepository batchRepository;
    private final RecallRepository recallRepository;
    private final RecallAuditEntryRepository auditRepository;
    private final HqClockService clockService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public RecallService(
            HqBatchRepository batchRepository,
            RecallRepository recallRepository,
            RecallAuditEntryRepository auditRepository,
            HqClockService clockService,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.batchRepository = batchRepository;
        this.recallRepository = recallRepository;
        this.auditRepository = auditRepository;
        this.clockService = clockService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public RecallReportItem issueRecall(IssueRecallRequest request) {
        HqBatchEntity primaryBatch = batchRepository.findById(request.batchId())
                .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + request.batchId()));

        if (recallRepository.findByBatchId(primaryBatch.getId()).isPresent()) {
            throw new IllegalStateException("Batch is already recalled: " + primaryBatch.getId());
        }

        Instant now = clock.instant();
        long nextClock = clockService.nextClock();

        List<HqBatchEntity> matchingBatches = batchRepository.findByBatchNumberAndMedicineId(
                primaryBatch.getBatchNumber(), primaryBatch.getMedicine().getId());
        for (HqBatchEntity batch : matchingBatches) {
            batch.transitionState(BatchState.RECALLED, now);
            batch.setVersionClock(nextClock);
            batchRepository.save(batch);
        }

        RecallEntity recall = new RecallEntity(
                UUID.randomUUID(),
                primaryBatch.getId(),
                primaryBatch.getMedicine().getId(),
                primaryBatch.getBatchNumber(),
                now,
                request.reason().trim(),
                request.issuedBy().trim(),
                nextClock
        );
        recallRepository.save(recall);

        eventPublisher.publishEvent(new RecallIssuedEvent(
                recall.getId(),
                recall.getBatchId(),
                recall.getMedicineId(),
                recall.getBatchNumber(),
                recall.getRecalledAt(),
                recall.getReason(),
                nextClock
        ));

        return buildReportItem(recall);
    }

    @Transactional(readOnly = true)
    public Page<RecallReportItem> getRecallReport(Pageable pageable) {
        return recallRepository.findAll(pageable).map(this::buildReportItem);
    }

    private RecallReportItem buildReportItem(RecallEntity recall) {
        List<HqBatchEntity> matchingBatches = batchRepository.findByBatchNumberAndMedicineId(
                recall.getBatchNumber(), recall.getMedicineId());
        List<RecallAuditEntryEntity> auditEntries = auditRepository.findByRecallId(recall.getId());

        Map<String, Integer> soldAfterByBranch = auditEntries.stream()
                .collect(Collectors.groupingBy(
                        RecallAuditEntryEntity::getBranchId,
                        Collectors.summingInt(RecallAuditEntryEntity::getQtySold)
                ));

        List<BranchRecallStockItem> breakdown = new ArrayList<>();
        int totalOnHand = 0;
        int totalSoldAfter = 0;

        for (HqBatchEntity batch : matchingBatches) {
            String branchId = batch.getBranch().getBranchId();
            int onHand = Math.max(0, batch.getQuantityOnHand());
            int soldAfter = soldAfterByBranch.getOrDefault(branchId, 0);
            totalOnHand += onHand;
            totalSoldAfter += soldAfter;
            breakdown.add(new BranchRecallStockItem(branchId, onHand, soldAfter));
        }

        return new RecallReportItem(
                recall.getId(),
                recall.getBatchId(),
                recall.getMedicineId(),
                recall.getBatchNumber(),
                recall.getRecalledAt(),
                recall.getReason(),
                recall.getIssuedBy(),
                totalOnHand,
                totalSoldAfter,
                breakdown
        );
    }
}
