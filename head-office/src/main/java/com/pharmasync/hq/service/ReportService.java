package com.pharmasync.hq.service;

import com.pharmasync.hq.config.HqInventoryProperties;
import com.pharmasync.hq.domain.BranchEntity;
import com.pharmasync.hq.domain.HqBatchEntity;
import com.pharmasync.hq.dto.BranchSyncStatusResponse;
import com.pharmasync.hq.dto.DashboardSummaryResponse;
import com.pharmasync.hq.dto.PrescriptionRegisterResponse;
import com.pharmasync.hq.dto.PriceVarianceResponse;
import com.pharmasync.hq.dto.StockCountTaskResponse;
import com.pharmasync.hq.repository.BranchRepository;
import com.pharmasync.hq.repository.BranchSyncOutboxAlertRepository;
import com.pharmasync.hq.repository.BranchTransferRepository;
import com.pharmasync.hq.repository.HqBatchRepository;
import com.pharmasync.hq.repository.MedicineRepository;
import com.pharmasync.hq.repository.PrescriptionRegisterRepository;
import com.pharmasync.hq.repository.PriceVarianceRecordRepository;
import com.pharmasync.hq.repository.ProcessedBranchOperationRepository;
import com.pharmasync.hq.repository.RecallRepository;
import com.pharmasync.hq.repository.StockCountTaskRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class ReportService {

    private final PrescriptionRegisterRepository prescriptionRepository;
    private final PriceVarianceRecordRepository priceVarianceRepository;
    private final StockCountTaskRepository stockCountTaskRepository;
    private final MedicineRepository medicineRepository;
    private final HqBatchRepository batchRepository;
    private final RecallRepository recallRepository;
    private final BranchRepository branchRepository;
    private final BranchTransferRepository transferRepository;
    private final BranchSyncOutboxAlertRepository alertRepository;
    private final ProcessedBranchOperationRepository processedOpRepository;
    private final HqInventoryProperties inventoryProperties;
    private final Clock clock;

    public ReportService(
            PrescriptionRegisterRepository prescriptionRepository,
            PriceVarianceRecordRepository priceVarianceRepository,
            StockCountTaskRepository stockCountTaskRepository,
            MedicineRepository medicineRepository,
            HqBatchRepository batchRepository,
            RecallRepository recallRepository,
            BranchRepository branchRepository,
            BranchTransferRepository transferRepository,
            BranchSyncOutboxAlertRepository alertRepository,
            ProcessedBranchOperationRepository processedOpRepository,
            HqInventoryProperties inventoryProperties,
            Clock clock
    ) {
        this.prescriptionRepository = prescriptionRepository;
        this.priceVarianceRepository = priceVarianceRepository;
        this.stockCountTaskRepository = stockCountTaskRepository;
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.recallRepository = recallRepository;
        this.branchRepository = branchRepository;
        this.transferRepository = transferRepository;
        this.alertRepository = alertRepository;
        this.processedOpRepository = processedOpRepository;
        this.inventoryProperties = inventoryProperties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<PrescriptionRegisterResponse> getPrescriptionRegister(Pageable pageable) {
        return prescriptionRepository.findAll(pageable).map(e -> new PrescriptionRegisterResponse(
                e.getId(),
                e.getOpId(),
                e.getBranchId(),
                e.getMedicineId(),
                e.getBatchId(),
                e.getQuantityDispensed(),
                e.getPrescriberRegNo(),
                e.getPatientName(),
                e.getPrescriptionDate(),
                e.getDispensedAt()
        ));
    }

    @Transactional(readOnly = true)
    public Page<PriceVarianceResponse> getPriceVariances(Pageable pageable) {
        return priceVarianceRepository.findAll(pageable).map(e -> new PriceVarianceResponse(
                e.getId(),
                e.getOpId(),
                e.getBranchId(),
                e.getMedicineId(),
                e.getBatchId(),
                e.getSoldPrice(),
                e.getCentralPrice(),
                e.getVarianceAmount(),
                e.getOccurredAt(),
                e.getRecordedAt()
        ));
    }

    @Transactional(readOnly = true)
    public Page<StockCountTaskResponse> getStockCountTasks(Pageable pageable) {
        return stockCountTaskRepository.findAll(pageable).map(e -> new StockCountTaskResponse(
                e.getId(),
                e.getBranchId(),
                e.getBatchId(),
                e.getMedicineId(),
                e.getOpId(),
                e.getObservedNegativeQty(),
                e.getStatus(),
                e.getCreatedAt()
        ));
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getDashboardSummary() {
        LocalDate cutoff = LocalDate.now(clock).plusDays(inventoryProperties.getExpiringWithinDays());
        List<HqBatchEntity> expiring = batchRepository.findAllExpiringBatches(cutoff);

        BigDecimal expiringValue = expiring.stream()
                .map(b -> b.getUnitCost().multiply(BigDecimal.valueOf(Math.max(0, b.getQuantityOnHand()))))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<BranchSyncStatusResponse> branchStatuses = branchRepository.findAll().stream()
                .map(this::toBranchStatus)
                .toList();

        return new DashboardSummaryResponse(
                medicineRepository.count(),
                batchRepository.count(),
                expiring.size(),
                expiringValue,
                recallRepository.count(),
                stockCountTaskRepository.countByStatus("OPEN"),
                transferRepository.countByDiscrepancyFlaggedTrue(),
                branchStatuses
        );
    }

    private BranchSyncStatusResponse toBranchStatus(BranchEntity branch) {
        long pendingDownstream = branch.getLastSyncAt() == null
                ? alertRepository.countByTargetBranchId(branch.getBranchId())
                : alertRepository.countByTargetBranchIdAndCreatedAtAfter(branch.getBranchId(), branch.getLastSyncAt());
        long processedOps = processedOpRepository.countByBranchId(branch.getBranchId());
        return new BranchSyncStatusResponse(
                branch.getBranchId(),
                branch.getName(),
                branch.getRegionCode(),
                branch.getLastSyncAt(),
                branch.getLastAckedLogicalClock(),
                pendingDownstream,
                processedOps
        );
    }
}
