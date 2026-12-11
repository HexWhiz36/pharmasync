package com.pharmasync.domain.sync.dto;

import java.time.Instant;
import java.util.UUID;

public record TransferSyncItem(
        UUID transferId,
        String sourceBranchId,
        String targetBranchId,
        UUID batchId,
        UUID medicineId,
        int dispatchedQty,
        String status,
        Instant dispatchedAt,
        long versionClock
) {
}
