package com.pharmasync.hq.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Observer pattern domain event emitted when HQ updates a medicine's regional price.
 */
public record PriceChangedEvent(
        UUID medicineId,
        String sku,
        String regionCode,
        BigDecimal newUnitPrice,
        long versionClock,
        Instant occurredAt
) {
}
