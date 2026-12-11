package com.pharmasync.branch.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record PosReceiveRequest(
        UUID batchId,
        @NotNull UUID medicineId,
        @NotBlank String batchNumber,
        @NotNull LocalDate expiryDate,
        @Min(1) int quantity
) {
}
