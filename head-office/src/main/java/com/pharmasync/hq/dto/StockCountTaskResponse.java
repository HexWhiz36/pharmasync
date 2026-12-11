package com.pharmasync.hq.dto;

import java.time.Instant;
import java.util.UUID;

public record StockCountTaskResponse(
        UUID id,
        String branchId,
        UUID batchId,
        UUID medicineId,
        UUID opId,
        int observedNegativeQty,
        String status,
        Instant createdAt
) {
}
