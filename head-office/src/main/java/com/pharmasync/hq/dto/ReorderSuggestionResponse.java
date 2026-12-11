package com.pharmasync.hq.dto;

import java.util.UUID;

public record ReorderSuggestionResponse(
        String branchId,
        UUID medicineId,
        String sku,
        String brandName,
        int currentStockOnHand,
        int unitsSoldLast30Days,
        double dailyVelocity,
        int leadTimeDays,
        int safetyStockUnits,
        int reorderPointUnits,
        int suggestedOrderQty
) {
}
