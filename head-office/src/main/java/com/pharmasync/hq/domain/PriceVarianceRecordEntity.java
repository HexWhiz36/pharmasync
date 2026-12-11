package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "price_variance_records")
public class PriceVarianceRecordEntity {

    @Id
    private UUID id;

    @Column(name = "op_id", nullable = false, unique = true)
    private UUID opId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "sold_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal soldPrice;

    @Column(name = "central_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal centralPrice;

    @Column(name = "variance_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal varianceAmount;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected PriceVarianceRecordEntity() {
    }

    public PriceVarianceRecordEntity(
            UUID id,
            UUID opId,
            String branchId,
            UUID medicineId,
            UUID batchId,
            BigDecimal soldPrice,
            BigDecimal centralPrice,
            BigDecimal varianceAmount,
            Instant occurredAt,
            Instant recordedAt
    ) {
        this.id = id;
        this.opId = opId;
        this.branchId = branchId;
        this.medicineId = medicineId;
        this.batchId = batchId;
        this.soldPrice = soldPrice;
        this.centralPrice = centralPrice;
        this.varianceAmount = varianceAmount;
        this.occurredAt = occurredAt;
        this.recordedAt = recordedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOpId() {
        return opId;
    }

    public String getBranchId() {
        return branchId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public BigDecimal getSoldPrice() {
        return soldPrice;
    }

    public BigDecimal getCentralPrice() {
        return centralPrice;
    }

    public BigDecimal getVarianceAmount() {
        return varianceAmount;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
