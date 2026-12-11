package com.pharmasync.branch.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record PosSaleRequest(
        @NotNull UUID medicineId,
        @NotBlank String packTier,
        @Min(1) int quantity,
        String prescriberRegNo,
        String patientName,
        LocalDate prescriptionDate
) {
}
