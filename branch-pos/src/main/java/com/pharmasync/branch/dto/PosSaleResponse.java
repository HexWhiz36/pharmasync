package com.pharmasync.branch.dto;

import com.pharmasync.domain.batch.BatchAllocation;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PosSaleResponse(
        String receiptNumber,
        int totalBaseUnitsSold,
        BigDecimal totalAmount,
        List<BatchAllocation> allocations,
        List<UUID> outboxOpIds,
        String printedReceipt
) {
}
