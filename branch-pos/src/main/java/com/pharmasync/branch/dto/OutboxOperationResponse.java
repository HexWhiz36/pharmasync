package com.pharmasync.branch.dto;

import com.pharmasync.domain.sync.OperationType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OutboxOperationResponse(
        UUID opId,
        long logicalClock,
        OperationType type,
        UUID medicineId,
        UUID batchId,
        int qtyDelta,
        BigDecimal unitPrice,
        Instant occurredAt,
        boolean synced,
        Instant syncedAt,
        int syncAttempts,
        String lastError
) {
}
