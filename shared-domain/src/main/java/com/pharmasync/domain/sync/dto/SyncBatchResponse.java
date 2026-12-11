package com.pharmasync.domain.sync.dto;

import java.util.List;

public record SyncBatchResponse(
        String branchId,
        long acknowledgedLogicalClock,
        long latestHqDeltaClock,
        List<OperationAck> operationAcks,
        List<CatalogueSyncItem> catalogueUpdates,
        List<RecallSyncItem> recallUpdates,
        List<TransferSyncItem> incomingTransfers
) {
}
