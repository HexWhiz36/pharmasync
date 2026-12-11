package com.pharmasync.domain.batch;

import java.time.LocalDate;
import java.util.UUID;

public record BatchAllocation(
        UUID batchId,
        String batchNumber,
        LocalDate expiryDate,
        int allocatedQuantity
) {
    public BatchAllocation {
        if (allocatedQuantity <= 0) {
            throw new IllegalArgumentException("allocatedQuantity must be positive");
        }
    }
}
