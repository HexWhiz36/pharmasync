package com.pharmasync.hq.dto;

import com.pharmasync.domain.catalogue.DosageForm;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record CreateMedicineRequest(
        @NotBlank String sku,
        @NotBlank String genericName,
        @NotBlank String brandName,
        @NotBlank String strength,
        @NotNull DosageForm dosageForm,
        @Min(1) int unitsPerStrip,
        @Min(1) int stripsPerBox,
        boolean prescriptionOnly,
        @NotBlank String defaultRegionCode,
        @NotNull @DecimalMin("0.01") BigDecimal defaultUnitPrice
) {
}
