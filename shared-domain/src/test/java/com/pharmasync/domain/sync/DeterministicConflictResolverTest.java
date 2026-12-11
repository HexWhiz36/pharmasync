package com.pharmasync.domain.sync;

import com.pharmasync.domain.batch.BatchState;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DeterministicConflictResolverTest {

    private final DeterministicConflictResolver resolver = new DeterministicConflictResolver();

    @Test
    void shouldDetectAllThreeCapAvailabilityConflictsDeterministically() {
        Instant recalledAt = Instant.parse("2026-12-10T10:00:00Z");
        Instant soldAt = Instant.parse("2026-12-11T12:00:00Z");

        BranchOperation op = new BranchOperation(
                UUID.randomUUID(),
                42L,
                OperationType.SALE,
                UUID.randomUUID(),
                -5,
                new BigDecimal("10.00"),
                soldAt,
                null
        );

        ConflictContext context = new ConflictContext(
                op,
                new BigDecimal("12.00"),
                -3,
                BatchState.RECALLED,
                recalledAt
        );

        ConflictResolutionResult result = resolver.resolve(context);

        assertThat(result.accepted()).isTrue();
        assertThat(result.priceVarianceLogged()).isTrue();
        assertThat(result.stockCountTaskRequired()).isTrue();
        assertThat(result.recallAuditFlagged()).isTrue();
        assertThat(result.conflicts())
                .extracting(DetectedConflict::type)
                .containsExactlyInAnyOrder(
                        ConflictType.PRICE_VARIANCE,
                        ConflictType.NEGATIVE_STOCK,
                        ConflictType.POST_RECALL_SALE
                );
    }

    @Test
    void shouldNotFlagPostRecallWhenSaleOccurredBeforeRecall() {
        Instant recalledAt = Instant.parse("2026-12-11T10:00:00Z");
        Instant soldAt = Instant.parse("2026-12-10T10:00:00Z");

        BranchOperation op = new BranchOperation(
                UUID.randomUUID(), 10L, OperationType.SALE, UUID.randomUUID(),
                -2, new BigDecimal("12.00"), soldAt, null);

        ConflictResolutionResult result = resolver.resolve(new ConflictContext(
                op, new BigDecimal("12.00"), 8, BatchState.RECALLED, recalledAt));

        assertThat(result.conflicts()).isEmpty();
        assertThat(result.recallAuditFlagged()).isFalse();
    }
}
