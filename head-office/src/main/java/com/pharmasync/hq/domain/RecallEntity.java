package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recalls")
public class RecallEntity {

    @Id
    private UUID id;

    @Column(name = "batch_id", nullable = false, unique = true)
    private UUID batchId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "batch_number", nullable = false, length = 64)
    private String batchNumber;

    @Column(name = "recalled_at", nullable = false)
    private Instant recalledAt;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "issued_by", nullable = false, length = 120)
    private String issuedBy;

    @Column(name = "version_clock", nullable = false)
    private long versionClock;

    protected RecallEntity() {
    }

    public RecallEntity(
            UUID id,
            UUID batchId,
            UUID medicineId,
            String batchNumber,
            Instant recalledAt,
            String reason,
            String issuedBy,
            long versionClock
    ) {
        this.id = id;
        this.batchId = batchId;
        this.medicineId = medicineId;
        this.batchNumber = batchNumber;
        this.recalledAt = recalledAt;
        this.reason = reason;
        this.issuedBy = issuedBy;
        this.versionClock = versionClock;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public String getBatchNumber() {
        return batchNumber;
    }

    public Instant getRecalledAt() {
        return recalledAt;
    }

    public String getReason() {
        return reason;
    }

    public String getIssuedBy() {
        return issuedBy;
    }

    public long getVersionClock() {
        return versionClock;
    }
}
