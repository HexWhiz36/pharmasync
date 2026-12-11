package com.pharmasync.domain.sync;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BranchOperationCommandTest {

    @Test
    void shouldExecuteCommandAgainstInventoryLedger() {
        List<String> events = new ArrayList<>();
        InventoryLedger ledger = new InventoryLedger() {
            @Override
            public void recordSale(UUID opId, UUID batchId, int quantitySold, BigDecimal unitPrice, Instant occurredAt, RxDetails rxDetails) {
                events.add("SALE:" + quantitySold + ":" + rxDetails.prescriberRegNo());
            }

            @Override
            public void recordReturn(UUID opId, UUID batchId, int quantityReturned, BigDecimal unitPrice, Instant occurredAt) {
                events.add("RETURN:" + quantityReturned);
            }

            @Override
            public void recordReceive(UUID opId, UUID batchId, int quantityReceived, BigDecimal unitPrice, Instant occurredAt) {
                events.add("RECEIVE:" + quantityReceived);
            }

            @Override
            public void recordStockCount(UUID opId, UUID batchId, int qtyDelta, Instant occurredAt) {
                events.add("COUNT:" + qtyDelta);
            }

            @Override
            public void recordTransferDispatch(UUID opId, UUID batchId, int quantityDispatched, Instant occurredAt) {
                events.add("TD:" + quantityDispatched);
            }

            @Override
            public void recordTransferReceive(UUID opId, UUID batchId, int quantityReceived, Instant occurredAt) {
                events.add("TR:" + quantityReceived);
            }
        };

        RxDetails rx = new RxDetails("REG-1024", "Amina Rahman", LocalDate.of(2026, 12, 12));
        BranchOperation sale = new BranchOperation(
                UUID.randomUUID(), 1L, OperationType.SALE, UUID.randomUUID(),
                -4, new BigDecimal("12.50"), Instant.now(), rx);

        sale.execute(ledger);
        assertThat(events).containsExactly("SALE:4:REG-1024");
    }

    @Test
    void shouldValidateSignOfQtyDeltaPerOperationType() {
        assertThatThrownBy(() -> new BranchOperation(
                UUID.randomUUID(), 1L, OperationType.SALE, UUID.randomUUID(),
                5, BigDecimal.TEN, Instant.now(), null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new BranchOperation(
                UUID.randomUUID(), 2L, OperationType.RECEIVE, UUID.randomUUID(),
                -5, BigDecimal.TEN, Instant.now(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
