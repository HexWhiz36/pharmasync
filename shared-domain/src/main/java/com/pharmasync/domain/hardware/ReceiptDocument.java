package com.pharmasync.domain.hardware;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ReceiptDocument(
        String receiptNumber,
        String branchId,
        String branchName,
        Instant issuedAt,
        List<ReceiptLine> lines,
        BigDecimal totalAmount,
        String customerOrPatient
) {
}
