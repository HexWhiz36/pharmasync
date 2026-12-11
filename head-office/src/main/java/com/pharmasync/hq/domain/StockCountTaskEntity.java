package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_count_tasks")
public class StockCountTaskEntity {

    @Id
    private UUID id;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "op_id", nullable = false)
    private UUID opId;

    @Column(name = "observed_negative_qty", nullable = false)
    private int observedNegativeQty;

    @Column(nullable = false, length = 32)
    private String status = "OPEN";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StockCountTaskEntity() {
    }

    public StockCountTaskEntity(
            UUID id,
            String branchId,
            UUID batchId,
            UUID medicineId,
            UUID opId,
            int observedNegativeQty,
            Instant createdAt
    ) {
        this.id = id;
        this.branchId = branchId;
        this.batchId = batchId;
        this.medicineId = medicineId;
        this.opId = opId;
        this.observedNegativeQty = observedNegativeQty;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getBranchId() {
        return branchId;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public UUID getOpId() {
        return opId;
    }

    public int getObservedNegativeQty() {
        return observedNegativeQty;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
