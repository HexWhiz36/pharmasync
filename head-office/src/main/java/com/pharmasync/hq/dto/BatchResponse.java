package com.pharmasync.hq.dto;

import com.pharmasync.domain.batch.BatchState;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BatchResponse(
        UUID id,
        UUID medicineId,
        String medicineSku,
        String brandName,
        String branchId,
        String batchNumber,
        LocalDate expiryDate,
        BatchState state,
        int quantityOnHand,
        BigDecimal unitCost,
        BigDecimal stockValue,
        Instant recalledAt
) {
}
