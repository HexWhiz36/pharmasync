package com.pharmasync.branch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "local_incoming_transfers")
public class LocalIncomingTransferEntity {

    @Id
    @Column(name = "transfer_id")
    private UUID transferId;

    @Column(name = "source_branch_id", nullable = false, length = 64)
    private String sourceBranchId;

    @Column(name = "target_branch_id", nullable = false, length = 64)
    private String targetBranchId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "dispatched_qty", nullable = false)
    private int dispatchedQty;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "dispatched_at", nullable = false)
    private Instant dispatchedAt;

    protected LocalIncomingTransferEntity() {
    }

    public LocalIncomingTransferEntity(
            UUID transferId,
            String sourceBranchId,
            String targetBranchId,
            UUID batchId,
            UUID medicineId,
            int dispatchedQty,
            String status,
            Instant dispatchedAt
    ) {
        this.transferId = transferId;
        this.sourceBranchId = sourceBranchId;
        this.targetBranchId = targetBranchId;
        this.batchId = batchId;
        this.medicineId = medicineId;
        this.dispatchedQty = dispatchedQty;
        this.status = status;
        this.dispatchedAt = dispatchedAt;
    }

    public UUID getTransferId() {
        return transferId;
    }

    public String getSourceBranchId() {
        return sourceBranchId;
    }

    public String getTargetBranchId() {
        return targetBranchId;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public int getDispatchedQty() {
        return dispatchedQty;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getDispatchedAt() {
        return dispatchedAt;
    }
}
