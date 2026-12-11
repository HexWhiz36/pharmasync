package com.pharmasync.hq.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateBatchRequest(
        UUID batchId,
        @NotNull UUID medicineId,
        @NotBlank String branchId,
        @NotBlank String batchNumber,
        @NotNull LocalDate expiryDate,
        @Min(0) int quantityOnHand,
        @NotNull @DecimalMin("0.00") BigDecimal unitCost
) {
}
