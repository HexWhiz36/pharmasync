package com.pharmasync.branch.dto;

import com.pharmasync.domain.batch.BatchState;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record LocalBatchResponse(
        UUID id,
        UUID medicineId,
        String sku,
        String brandName,
        String batchNumber,
        LocalDate expiryDate,
        BatchState state,
        int quantityOnHand,
        Instant recalledAt
) {
}
