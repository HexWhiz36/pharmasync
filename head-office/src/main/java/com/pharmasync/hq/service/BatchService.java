package com.pharmasync.hq.service;

import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.hq.config.HqInventoryProperties;
import com.pharmasync.hq.domain.BranchEntity;
import com.pharmasync.hq.domain.HqBatchEntity;
import com.pharmasync.hq.domain.MedicineEntity;
import com.pharmasync.hq.dto.BatchResponse;
import com.pharmasync.hq.dto.CreateBatchRequest;
import com.pharmasync.hq.repository.BranchRepository;
import com.pharmasync.hq.repository.HqBatchRepository;
import com.pharmasync.hq.repository.MedicineRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class BatchService {

    private final HqBatchRepository batchRepository;
    private final MedicineRepository medicineRepository;
    private final BranchRepository branchRepository;
    private final HqClockService clockService;
    private final HqInventoryProperties inventoryProperties;
    private final Clock clock;

    public BatchService(
            HqBatchRepository batchRepository,
            MedicineRepository medicineRepository,
            BranchRepository branchRepository,
            HqClockService clockService,
            HqInventoryProperties inventoryProperties,
            Clock clock
    ) {
        this.batchRepository = batchRepository;
        this.medicineRepository = medicineRepository;
        this.branchRepository = branchRepository;
        this.clockService = clockService;
        this.inventoryProperties = inventoryProperties;
        this.clock = clock;
    }

    @Transactional
    public BatchResponse createBatch(CreateBatchRequest request) {
        MedicineEntity medicine = medicineRepository.findById(request.medicineId())
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found: " + request.medicineId()));
        BranchEntity branch = branchRepository.findById(request.branchId())
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found: " + request.branchId()));

        LocalDate today = LocalDate.now(clock);
        BatchState initialState = !request.expiryDate().isAfter(today) ? BatchState.EXPIRED : BatchState.ACTIVE;
        UUID id = request.batchId() != null ? request.batchId() : UUID.randomUUID();
        long nextClock = clockService.nextClock();

        HqBatchEntity batch = new HqBatchEntity(
                id,
                medicine,
                branch,
                request.batchNumber().trim(),
                request.expiryDate(),
                initialState,
                request.quantityOnHand(),
                request.unitCost(),
                nextClock
        );
        batchRepository.save(batch);
        return toResponse(batch);
    }

    @Transactional(readOnly = true)
    public Page<BatchResponse> listBatches(Pageable pageable) {
        return batchRepository.findAllWithDetails(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<BatchResponse> listExpiringBatches(Integer daysOverride, Pageable pageable) {
        int days = daysOverride != null && daysOverride > 0 ? daysOverride : inventoryProperties.getExpiringWithinDays();
        LocalDate cutoff = LocalDate.now(clock).plusDays(days);
        return batchRepository.findExpiringBatches(cutoff, pageable).map(this::toResponse);
    }

    @Transactional
    public BatchResponse transitionState(UUID batchId, BatchState targetState) {
        HqBatchEntity batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));
        batch.transitionState(targetState, clock.instant());
        batch.setVersionClock(clockService.nextClock());
        batchRepository.save(batch);
        return toResponse(batch);
    }

    public BatchResponse toResponse(HqBatchEntity b) {
        BigDecimal stockValue = b.getUnitCost().multiply(BigDecimal.valueOf(Math.max(0, b.getQuantityOnHand())));
        return new BatchResponse(
                b.getId(),
                b.getMedicine().getId(),
                b.getMedicine().getSku(),
                b.getMedicine().getBrandName(),
                b.getBranch().getBranchId(),
                b.getBatchNumber(),
                b.getExpiryDate(),
                b.getState(),
                b.getQuantityOnHand(),
                b.getUnitCost(),
                stockValue,
                b.getRecalledAt()
        );
    }
}
