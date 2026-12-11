package com.pharmasync.hq.dto;

import java.time.Instant;

public record BranchSyncStatusResponse(
        String branchId,
        String branchName,
        String regionCode,
        Instant lastSyncAt,
        long lastAckedLogicalClock,
        long pendingOperationsCount,
        long processedOperationsCount
) {
}
