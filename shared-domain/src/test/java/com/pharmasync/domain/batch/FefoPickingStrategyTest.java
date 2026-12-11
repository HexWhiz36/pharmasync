package com.pharmasync.domain.batch;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FefoPickingStrategyTest {

    private final FefoPickingStrategy strategy = new FefoPickingStrategy();
    private final LocalDate today = LocalDate.of(2026, 12, 12);
    private final UUID medId = UUID.randomUUID();

    @Test
    void shouldPickEarliestNonExpiredActiveBatchesFirst() {
        StockBatch expired = new StockBatch(UUID.randomUUID(), medId, "B-EXP", today.minusDays(1), BatchState.ACTIVE, 100, null);
        StockBatch recalled = new StockBatch(UUID.randomUUID(), medId, "B-REC", today.plusDays(15), BatchState.RECALLED, 100, Instant.now());
        StockBatch quarantined = new StockBatch(UUID.randomUUID(), medId, "B-Q", today.plusDays(10), BatchState.QUARANTINED, 100, null);
        StockBatch later = new StockBatch(UUID.randomUUID(), medId, "B-LATE", today.plusDays(180), BatchState.ACTIVE, 50, null);
        StockBatch soonest = new StockBatch(UUID.randomUUID(), medId, "B-SOON", today.plusDays(30), BatchState.ACTIVE, 15, null);

        List<BatchAllocation> allocations = strategy.allocate(
                List.of(expired, recalled, quarantined, later, soonest), 25, today);

        assertThat(allocations).hasSize(2);
        assertThat(allocations.get(0).batchNumber()).isEqualTo("B-SOON");
        assertThat(allocations.get(0).allocatedQuantity()).isEqualTo(15);
        assertThat(allocations.get(1).batchNumber()).isEqualTo("B-LATE");
        assertThat(allocations.get(1).allocatedQuantity()).isEqualTo(10);
    }

    @Test
    void shouldThrowWhenSellableStockIsInsufficient() {
        StockBatch batch = new StockBatch(UUID.randomUUID(), medId, "B-1", today.plusDays(60), BatchState.ACTIVE, 5, null);

        assertThatThrownBy(() -> strategy.allocate(List.of(batch), 10, today))
                .isInstanceOf(InsufficientSellableStockException.class)
                .hasMessageContaining("requested 10, available 5");
    }
}
