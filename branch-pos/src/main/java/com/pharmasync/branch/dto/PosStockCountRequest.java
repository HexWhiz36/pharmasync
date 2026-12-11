package com.pharmasync.branch.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record PosStockCountRequest(
        @NotNull UUID batchId,
        @Min(0) int countedQuantity
) {
}
