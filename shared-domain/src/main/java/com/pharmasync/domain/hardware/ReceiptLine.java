package com.pharmasync.domain.hardware;

import java.math.BigDecimal;

public record ReceiptLine(
        String medicineName,
        String batchNumber,
        int quantity,
        String unitName,
        BigDecimal unitPrice,
        BigDecimal lineTotal
) {
}
