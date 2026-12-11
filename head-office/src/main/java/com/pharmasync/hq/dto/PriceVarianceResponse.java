package com.pharmasync.hq.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PriceVarianceResponse(
        UUID id,
        UUID opId,
        String branchId,
        UUID medicineId,
        UUID batchId,
        BigDecimal soldPrice,
        BigDecimal centralPrice,
        BigDecimal varianceAmount,
        Instant occurredAt,
        Instant recordedAt
) {
}
