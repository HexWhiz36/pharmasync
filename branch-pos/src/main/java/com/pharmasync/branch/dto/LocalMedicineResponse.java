package com.pharmasync.branch.dto;

import com.pharmasync.domain.catalogue.DosageForm;

import java.math.BigDecimal;
import java.util.UUID;

public record LocalMedicineResponse(
        UUID id,
        String sku,
        String genericName,
        String brandName,
        String strength,
        DosageForm dosageForm,
        int unitsPerStrip,
        int stripsPerBox,
        boolean prescriptionOnly,
        BigDecimal unitPrice
) {
}
