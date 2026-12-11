package com.pharmasync.domain.sync.dto;

import com.pharmasync.domain.catalogue.DosageForm;

import java.math.BigDecimal;
import java.util.UUID;

public record CatalogueSyncItem(
        UUID medicineId,
        String sku,
        String genericName,
        String brandName,
        String strength,
        DosageForm form,
        int unitsPerStrip,
        int stripsPerBox,
        boolean prescriptionOnly,
        String regionCode,
        BigDecimal unitPrice,
        long versionClock,
        boolean active
) {
}
