package com.pharmasync.domain.batch;

import java.time.LocalDate;
import java.util.List;

/**
 * Strategy pattern for selecting batches to fulfill a requested quantity.
 */
public interface BatchPickingStrategy {

    List<BatchAllocation> allocate(List<StockBatch> batches, int requestedBaseUnits, LocalDate asOfDate);
}
