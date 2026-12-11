package com.pharmasync.hq.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record DispatchTransferRequest(
        @NotBlank String sourceBranchId,
        @NotBlank String targetBranchId,
        @NotNull UUID batchId,
        @Min(1) int dispatchedQty
) {
}
