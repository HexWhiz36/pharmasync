package com.pharmasync.domain.batch;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * First-Expiry-First-Out (FEFO) batch picking strategy.
 * Excludes expired, recalled, quarantined, and non-positive batches.
 */
public class FefoPickingStrategy implements BatchPickingStrategy {

    private static final Comparator<StockBatch> FEFO_COMPARATOR = Comparator
            .comparing(StockBatch::expiryDate)
            .thenComparing(StockBatch::batchNumber)
            .thenComparing(StockBatch::batchId);

    @Override
    public List<BatchAllocation> allocate(List<StockBatch> batches, int requestedBaseUnits, LocalDate asOfDate) {
        Objects.requireNonNull(batches, "batches must not be null");
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        if (requestedBaseUnits <= 0) {
            throw new IllegalArgumentException("requestedBaseUnits must be positive: " + requestedBaseUnits);
        }

        List<StockBatch> eligible = batches.stream()
                .filter(batch -> batch.canSellOn(asOfDate))
                .sorted(FEFO_COMPARATOR)
                .toList();

        int remaining = requestedBaseUnits;
        int totalAvailable = 0;
        List<BatchAllocation> allocations = new ArrayList<>();

        for (StockBatch batch : eligible) {
            totalAvailable += batch.quantityOnHand();
            if (remaining <= 0) {
                continue;
            }
            int take = Math.min(remaining, batch.quantityOnHand());
            allocations.add(new BatchAllocation(
                    batch.batchId(),
                    batch.batchNumber(),
                    batch.expiryDate(),
                    take
            ));
            remaining -= take;
        }

        if (remaining > 0) {
            throw new InsufficientSellableStockException(requestedBaseUnits, totalAvailable);
        }

        return List.copyOf(allocations);
    }
}
