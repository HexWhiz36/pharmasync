package com.pharmasync.hq.dto;

import java.math.BigDecimal;
import java.util.List;

public record DashboardSummaryResponse(
        long totalMedicines,
        long totalBatches,
        long expiringWithin90DaysCount,
        BigDecimal expiringWithin90DaysValue,
        long activeRecallsCount,
        long openStockCountTasks,
        long flaggedTransfersCount,
        List<BranchSyncStatusResponse> branchStatuses
) {
}
