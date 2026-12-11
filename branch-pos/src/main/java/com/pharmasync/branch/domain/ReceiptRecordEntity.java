package com.pharmasync.branch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "receipt_records")
public class ReceiptRecordEntity {

    @Id
    private UUID id;

    @Column(name = "receipt_number", nullable = false, unique = true, length = 64)
    private String receiptNumber;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "patient_name", length = 160)
    private String patientName;

    @Column(name = "printed_text", nullable = false, length = 4000)
    private String printedText;

    protected ReceiptRecordEntity() {
    }

    public ReceiptRecordEntity(
            UUID id,
            String receiptNumber,
            Instant issuedAt,
            BigDecimal totalAmount,
            String patientName,
            String printedText
    ) {
        this.id = id;
        this.receiptNumber = receiptNumber;
        this.issuedAt = issuedAt;
        this.totalAmount = totalAmount;
        this.patientName = patientName;
        this.printedText = printedText;
    }

    public UUID getId() {
        return id;
    }

    public String getReceiptNumber() {
        return receiptNumber;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getPatientName() {
        return patientName;
    }

    public String getPrintedText() {
        return printedText;
    }
}
