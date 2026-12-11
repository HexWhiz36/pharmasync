package com.pharmasync.hq.dto;

import com.pharmasync.domain.catalogue.DosageForm;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record MedicineResponse(
        UUID id,
        String sku,
        String genericName,
        String brandName,
        String strength,
        DosageForm dosageForm,
        int unitsPerStrip,
        int stripsPerBox,
        int tabletsPerBox,
        boolean prescriptionOnly,
        boolean active,
        long versionClock,
        Instant updatedAt,
        Map<String, BigDecimal> regionalPrices
) {
}
