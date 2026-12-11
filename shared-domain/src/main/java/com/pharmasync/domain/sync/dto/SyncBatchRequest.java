package com.pharmasync.domain.sync.dto;

import java.util.List;

public record SyncBatchRequest(
        String branchId,
        long lastKnownDeltaClock,
        List<OperationPayload> operations
) {
}
