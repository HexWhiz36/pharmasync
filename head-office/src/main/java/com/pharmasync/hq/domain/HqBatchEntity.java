package com.pharmasync.hq.domain;

import com.pharmasync.domain.batch.BatchState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "hq_batches")
public class HqBatchEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicine_id", nullable = false)
    private MedicineEntity medicine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private BranchEntity branch;

    @Column(name = "batch_number", nullable = false, length = 64)
    private String batchNumber;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BatchState state;

    @Column(name = "quantity_on_hand", nullable = false)
    private int quantityOnHand;

    @Column(name = "unit_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitCost;

    @Column(name = "recalled_at")
    private Instant recalledAt;

    @Column(name = "version_clock", nullable = false)
    private long versionClock;

    protected HqBatchEntity() {
    }

    public HqBatchEntity(
            UUID id,
            MedicineEntity medicine,
            BranchEntity branch,
            String batchNumber,
            LocalDate expiryDate,
            BatchState state,
            int quantityOnHand,
            BigDecimal unitCost,
            long versionClock
    ) {
        this.id = id;
        this.medicine = medicine;
        this.branch = branch;
        this.batchNumber = batchNumber;
        this.expiryDate = expiryDate;
        this.state = state;
        this.quantityOnHand = quantityOnHand;
        this.unitCost = unitCost;
        this.versionClock = versionClock;
    }

    public void transitionState(BatchState nextState, Instant now) {
        this.state = this.state.transitionTo(nextState);
        if (nextState == BatchState.RECALLED && this.recalledAt == null) {
            this.recalledAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public MedicineEntity getMedicine() {
        return medicine;
    }

    public BranchEntity getBranch() {
        return branch;
    }

    public String getBatchNumber() {
        return batchNumber;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public BatchState getState() {
        return state;
    }

    public void setState(BatchState state) {
        this.state = state;
    }

    public int getQuantityOnHand() {
        return quantityOnHand;
    }

    public void setQuantityOnHand(int quantityOnHand) {
        this.quantityOnHand = quantityOnHand;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public Instant getRecalledAt() {
        return recalledAt;
    }

    public void setRecalledAt(Instant recalledAt) {
        this.recalledAt = recalledAt;
    }

    public long getVersionClock() {
        return versionClock;
    }

    public void setVersionClock(long versionClock) {
        this.versionClock = versionClock;
    }
}
