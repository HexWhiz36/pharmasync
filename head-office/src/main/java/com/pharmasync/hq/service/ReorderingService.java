package com.pharmasync.hq.service;

import com.pharmasync.domain.sync.OperationType;
import com.pharmasync.hq.config.HqInventoryProperties;
import com.pharmasync.hq.domain.BranchEntity;
import com.pharmasync.hq.domain.HqBatchEntity;
import com.pharmasync.hq.domain.MedicineEntity;
import com.pharmasync.hq.domain.ProcessedBranchOperationEntity;
import com.pharmasync.hq.dto.ReorderSuggestionResponse;
import com.pharmasync.hq.repository.BranchRepository;
import com.pharmasync.hq.repository.HqBatchRepository;
import com.pharmasync.hq.repository.MedicineRepository;
import com.pharmasync.hq.repository.ProcessedBranchOperationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ReorderingService {

    private final BranchRepository branchRepository;
    private final MedicineRepository medicineRepository;
    private final HqBatchRepository batchRepository;
    private final ProcessedBranchOperationRepository operationRepository;
    private final HqInventoryProperties properties;
    private final Clock clock;

    public ReorderingService(
            BranchRepository branchRepository,
            MedicineRepository medicineRepository,
            HqBatchRepository batchRepository,
            ProcessedBranchOperationRepository operationRepository,
            HqInventoryProperties properties,
            Clock clock
    ) {
        this.branchRepository = branchRepository;
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.operationRepository = operationRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<ReorderSuggestionResponse> calculateSuggestions(Pageable pageable) {
        int windowDays = properties.getVelocityWindowDays();
        int leadTimeDays = properties.getDefaultLeadTimeDays();
        int safetyDays = properties.getDefaultSafetyStockDays();
        Instant since = clock.instant().minus(windowDays, ChronoUnit.DAYS);

        List<ProcessedBranchOperationEntity> recentSales = operationRepository
                .findByOperationTypeAndOccurredAtAfter(OperationType.SALE, since);

        Map<String, Integer> soldByBranchAndMedicine = recentSales.stream()
                .collect(Collectors.groupingBy(
                        op -> op.getBranchId() + "::" + op.getMedicineId(),
                        Collectors.summingInt(op -> Math.abs(op.getQtyDelta()))
                ));

        List<BranchEntity> branches = branchRepository.findAll();
        List<MedicineEntity> medicines = medicineRepository.findAll();

        List<ReorderSuggestionResponse> all = new ArrayList<>();
        for (BranchEntity branch : branches) {
            for (MedicineEntity medicine : medicines) {
                List<HqBatchEntity> batches = batchRepository.findByBranchBranchIdAndMedicineId(
                        branch.getBranchId(), medicine.getId());
                int currentStock = batches.stream()
                        .filter(b -> b.getState().canSell())
                        .mapToInt(HqBatchEntity::getQuantityOnHand)
                        .sum();

                int soldLast30 = soldByBranchAndMedicine.getOrDefault(
                        branch.getBranchId() + "::" + medicine.getId(), 0);
                double dailyVelocity = (double) soldLast30 / windowDays;
                int safetyStockUnits = (int) Math.ceil(dailyVelocity * safetyDays);
                int reorderPoint = (int) Math.ceil(dailyVelocity * leadTimeDays) + safetyStockUnits;
                int suggestedOrder = Math.max(0, reorderPoint - currentStock);

                all.add(new ReorderSuggestionResponse(
                        branch.getBranchId(),
                        medicine.getId(),
                        medicine.getSku(),
                        medicine.getBrandName(),
                        currentStock,
                        soldLast30,
                        Math.round(dailyVelocity * 100.0) / 100.0,
                        leadTimeDays,
                        safetyStockUnits,
                        reorderPoint,
                        suggestedOrder
                ));
            }
        }

        int start = (int) pageable.getOffset();
        if (start >= all.size()) {
            return new PageImpl<>(List.of(), pageable, all.size());
        }
        int end = Math.min(start + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(start, end), pageable, all.size());
    }
}
