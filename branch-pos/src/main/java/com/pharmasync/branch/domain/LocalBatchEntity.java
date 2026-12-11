package com.pharmasync.branch.domain;

import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.domain.batch.StockBatch;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "local_batches")
public class LocalBatchEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicine_id", nullable = false)
    private LocalMedicineEntity medicine;

    @Column(name = "batch_number", nullable = false, length = 64)
    private String batchNumber;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BatchState state;

    @Column(name = "quantity_on_hand", nullable = false)
    private int quantityOnHand;

    @Column(name = "recalled_at")
    private Instant recalledAt;

    protected LocalBatchEntity() {
    }

    public LocalBatchEntity(
            UUID id,
            LocalMedicineEntity medicine,
            String batchNumber,
            LocalDate expiryDate,
            BatchState state,
            int quantityOnHand
    ) {
        this.id = id;
        this.medicine = medicine;
        this.batchNumber = batchNumber;
        this.expiryDate = expiryDate;
        this.state = state;
        this.quantityOnHand = quantityOnHand;
    }

    public StockBatch toDomain() {
        return new StockBatch(id, medicine.getId(), batchNumber, expiryDate, state, quantityOnHand, recalledAt);
    }

    public void markRecalled(Instant recalledAt) {
        this.state = this.state.transitionTo(BatchState.RECALLED);
        if (this.recalledAt == null) {
            this.recalledAt = recalledAt;
        }
    }

    public UUID getId() {
        return id;
    }

    public LocalMedicineEntity getMedicine() {
        return medicine;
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

    public Instant getRecalledAt() {
        return recalledAt;
    }

    public void setRecalledAt(Instant recalledAt) {
        this.recalledAt = recalledAt;
    }
}
