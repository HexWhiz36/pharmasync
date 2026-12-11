package com.pharmasync.branch.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record PosTransferRequest(
        @NotNull UUID batchId,
        @Min(1) int quantity
) {
}
