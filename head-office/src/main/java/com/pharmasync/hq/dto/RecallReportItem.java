package com.pharmasync.hq.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RecallReportItem(
        UUID recallId,
        UUID batchId,
        UUID medicineId,
        String batchNumber,
        Instant recalledAt,
        String reason,
        String issuedBy,
        int totalQuantityOnHandAcrossBranches,
        int totalUnitsSoldAfterRecall,
        List<BranchRecallStockItem> branchBreakdown
) {
}
