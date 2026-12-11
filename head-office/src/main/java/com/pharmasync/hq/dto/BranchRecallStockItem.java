package com.pharmasync.hq.dto;

public record BranchRecallStockItem(
        String branchId,
        int quantityOnHand,
        int unitsSoldAfterRecall
) {
}
