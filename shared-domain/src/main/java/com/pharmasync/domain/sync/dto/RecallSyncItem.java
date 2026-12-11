package com.pharmasync.domain.sync.dto;

import java.time.Instant;
import java.util.UUID;

public record RecallSyncItem(
        UUID recallId,
        UUID batchId,
        UUID medicineId,
        String batchNumber,
        Instant recalledAt,
        String reason,
        long versionClock
) {
}
