package com.pharmasync.branch.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReceiptResponse(
        UUID id,
        String receiptNumber,
        Instant issuedAt,
        BigDecimal totalAmount,
        String patientName,
        String printedText
) {
}
