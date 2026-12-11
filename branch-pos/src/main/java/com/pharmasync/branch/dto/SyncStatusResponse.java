package com.pharmasync.branch.dto;

import java.time.Instant;

public record SyncStatusResponse(
        String branchId,
        String branchName,
        long pendingOperationsCount,
        long nextLogicalClock,
        long lastAckedLogicalClock,
        long lastHqDeltaClock,
        Instant lastSyncSuccessAt,
        Instant lastSyncAttemptAt,
        String lastSyncError
) {
}
