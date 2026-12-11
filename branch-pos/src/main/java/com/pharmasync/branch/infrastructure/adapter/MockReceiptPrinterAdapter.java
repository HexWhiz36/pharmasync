package com.pharmasync.branch.infrastructure.adapter;

import com.pharmasync.domain.hardware.ReceiptDocument;
import com.pharmasync.domain.hardware.ReceiptLine;
import com.pharmasync.domain.hardware.ReceiptPrinterPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Adapter pattern implementation formatting and printing POS thermal receipts.
 */
@Component
public class MockReceiptPrinterAdapter implements ReceiptPrinterPort {

    private static final Logger log = LoggerFactory.getLogger(MockReceiptPrinterAdapter.class);

    @Override
    public String printReceipt(ReceiptDocument document) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== PHARMASYNC POS RECEIPT ===\n");
        sb.append("Branch: ").append(document.branchName()).append(" (").append(document.branchId()).append(")\n");
        sb.append("Receipt #: ").append(document.receiptNumber()).append("\n");
        sb.append("Issued At: ").append(document.issuedAt()).append("\n");
        if (document.customerOrPatient() != null && !document.customerOrPatient().isBlank()) {
            sb.append("Patient: ").append(document.customerOrPatient()).append("\n");
        }
        sb.append("------------------------------\n");
        for (ReceiptLine line : document.lines()) {
            sb.append(line.medicineName())
                    .append(" [").append(line.batchNumber()).append("] ")
                    .append(line.quantity()).append(" ").append(line.unitName())
                    .append(" @ ").append(line.unitPrice())
                    .append(" = ").append(line.lineTotal()).append("\n");
        }
        sb.append("------------------------------\n");
        sb.append("TOTAL: ").append(document.totalAmount()).append("\n");
        sb.append("==============================\n");

        String rendered = sb.toString();
        log.info("Mock printed receipt {} (total={})", document.receiptNumber(), document.totalAmount());
        return rendered;
    }
}
