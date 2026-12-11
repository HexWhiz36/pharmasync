package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "branch_transfers")
public class BranchTransferEntity {

    @Id
    private UUID id;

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

    @Column(name = "received_qty")
    private Integer receivedQty;

    @Column(name = "discrepancy_qty", nullable = false)
    private int discrepancyQty = 0;

    @Column(name = "discrepancy_flagged", nullable = false)
    private boolean discrepancyFlagged = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TransferStatus status;

    @Column(name = "dispatched_at", nullable = false)
    private Instant dispatchedAt;

    @Column(name = "received_at")
    private Instant receivedAt;

    @Column(name = "version_clock", nullable = false)
    private long versionClock;

    protected BranchTransferEntity() {
    }

    public BranchTransferEntity(
            UUID id,
            String sourceBranchId,
            String targetBranchId,
            UUID batchId,
            UUID medicineId,
            int dispatchedQty,
            Instant dispatchedAt,
            long versionClock
    ) {
        this.id = id;
        this.sourceBranchId = sourceBranchId;
        this.targetBranchId = targetBranchId;
        this.batchId = batchId;
        this.medicineId = medicineId;
        this.dispatchedQty = dispatchedQty;
        this.status = TransferStatus.DISPATCHED;
        this.dispatchedAt = dispatchedAt;
        this.versionClock = versionClock;
    }

    public void markInTransit(long nextClock) {
        if (this.status != TransferStatus.DISPATCHED) {
            throw new IllegalStateException("Transfer must be DISPATCHED before IN_TRANSIT, current: " + status);
        }
        this.status = TransferStatus.IN_TRANSIT;
        this.versionClock = nextClock;
    }

    public void receive(int actualReceivedQty, Instant now, long nextClock) {
        if (this.status != TransferStatus.DISPATCHED && this.status != TransferStatus.IN_TRANSIT) {
            throw new IllegalStateException("Transfer already received or invalid state: " + status);
        }
        if (actualReceivedQty < 0) {
            throw new IllegalArgumentException("receivedQty must be non-negative");
        }
        this.receivedQty = actualReceivedQty;
        this.discrepancyQty = actualReceivedQty - this.dispatchedQty;
        this.discrepancyFlagged = this.discrepancyQty != 0;
        this.status = TransferStatus.RECEIVED;
        this.receivedAt = now;
        this.versionClock = nextClock;
    }

    public UUID getId() {
        return id;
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

    public Integer getReceivedQty() {
        return receivedQty;
    }

    public int getDiscrepancyQty() {
        return discrepancyQty;
    }

    public boolean isDiscrepancyFlagged() {
        return discrepancyFlagged;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public Instant getDispatchedAt() {
        return dispatchedAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public long getVersionClock() {
        return versionClock;
    }
}
