package com.pharmasync.domain.sync;

import com.pharmasync.domain.batch.BatchState;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Deterministic CAP-Availability conflict resolver (FR5):
 * 1. Offline sale at stale price -> sale stands; price variance logged.
 * 2. Stock drops below zero after sync -> op accepted; Stock Count Task auto-created.
 * 3. Batch recalled while branch offline -> sales with occurredAt > recalledAt flagged in Recall Audit.
 */
public class DeterministicConflictResolver implements ConflictResolutionStrategy {

    @Override
    public ConflictResolutionResult resolve(ConflictContext context) {
        Objects.requireNonNull(context, "context must not be null");
        BranchOperation op = context.operation();
        List<DetectedConflict> conflicts = new ArrayList<>();
        boolean priceVariance = false;
        boolean stockCountRequired = false;
        boolean recallAudit = false;

        // Rule 1: Branch sold at old price after central price change -> sale stands; price variance logged
        if (op.type() == OperationType.SALE
                && context.currentCentralPrice() != null
                && op.unitPrice().compareTo(context.currentCentralPrice()) != 0) {
            BigDecimal diff = op.unitPrice().subtract(context.currentCentralPrice());
            conflicts.add(new DetectedConflict(
                    ConflictType.PRICE_VARIANCE,
                    op.opId(),
                    op.batchId(),
                    "Offline sale at price " + op.unitPrice() + " vs central price "
                            + context.currentCentralPrice() + " (delta " + diff + ")",
                    context.currentCentralPrice(),
                    op.unitPrice(),
                    context.resultingQuantityOnHand(),
                    op.occurredAt(),
                    context.batchRecalledAt()
            ));
            priceVariance = true;
        }

        // Rule 2: Stock drops below zero after sync -> op accepted; Stock Count Task auto-created
        if (context.resultingQuantityOnHand() < 0) {
            conflicts.add(new DetectedConflict(
                    ConflictType.NEGATIVE_STOCK,
                    op.opId(),
                    op.batchId(),
                    "Post-sync stock dropped below zero: " + context.resultingQuantityOnHand(),
                    context.currentCentralPrice(),
                    op.unitPrice(),
                    context.resultingQuantityOnHand(),
                    op.occurredAt(),
                    context.batchRecalledAt()
            ));
            stockCountRequired = true;
        }

        // Rule 3: Batch recalled while branch offline -> sales with occurredAt > recalledAt flagged in Recall Audit
        if (op.type() == OperationType.SALE
                && context.currentBatchState() == BatchState.RECALLED
                && context.batchRecalledAt() != null
                && op.occurredAt().isAfter(context.batchRecalledAt())) {
            conflicts.add(new DetectedConflict(
                    ConflictType.POST_RECALL_SALE,
                    op.opId(),
                    op.batchId(),
                    "Sale occurred at " + op.occurredAt() + " after recall at " + context.batchRecalledAt(),
                    context.currentCentralPrice(),
                    op.unitPrice(),
                    context.resultingQuantityOnHand(),
                    op.occurredAt(),
                    context.batchRecalledAt()
            ));
            recallAudit = true;
        }

        return new ConflictResolutionResult(
                true,
                List.copyOf(conflicts),
                priceVariance,
                stockCountRequired,
                recallAudit
        );
    }
}
