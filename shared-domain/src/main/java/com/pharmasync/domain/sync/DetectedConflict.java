package com.pharmasync.domain.sync;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DetectedConflict(
        ConflictType type,
        UUID opId,
        UUID batchId,
        String summary,
        BigDecimal expectedPrice,
        BigDecimal actualPrice,
        Integer resultingStock,
        Instant occurredAt,
        Instant recalledAt
) {
}
