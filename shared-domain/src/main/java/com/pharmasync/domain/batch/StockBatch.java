package com.pharmasync.domain.batch;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain representation of a medicine stock batch.
 */
public record StockBatch(
        UUID batchId,
        UUID medicineId,
        String batchNumber,
        LocalDate expiryDate,
        BatchState state,
        int quantityOnHand,
        Instant recalledAt
) {

    public StockBatch {
        Objects.requireNonNull(batchId, "batchId must not be null");
        Objects.requireNonNull(medicineId, "medicineId must not be null");
        if (batchNumber == null || batchNumber.isBlank()) {
            throw new IllegalArgumentException("batchNumber must not be blank");
        }
        Objects.requireNonNull(expiryDate, "expiryDate must not be null");
        Objects.requireNonNull(state, "state must not be null");
    }

    public boolean isExpiredAsOf(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        return !expiryDate.isAfter(asOfDate);
    }

    public boolean canSellOn(LocalDate asOfDate) {
        return state.canSell() && !isExpiredAsOf(asOfDate) && quantityOnHand > 0;
    }

    public StockBatch transitionTo(BatchState nextState, Instant transitionedAt) {
        BatchState target = this.state.transitionTo(nextState);
        Instant nextRecalledAt = target == BatchState.RECALLED
                ? (this.recalledAt != null ? this.recalledAt : Objects.requireNonNull(transitionedAt))
                : this.recalledAt;
        return new StockBatch(batchId, medicineId, batchNumber, expiryDate, target, quantityOnHand, nextRecalledAt);
    }

    public StockBatch withQuantityOnHand(int newQuantity) {
        return new StockBatch(batchId, medicineId, batchNumber, expiryDate, state, newQuantity, recalledAt);
    }
}
