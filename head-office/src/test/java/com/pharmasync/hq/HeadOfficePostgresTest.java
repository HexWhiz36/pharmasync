package com.pharmasync.hq;

import com.pharmasync.domain.catalogue.DosageForm;
import com.pharmasync.domain.sync.OperationType;
import com.pharmasync.domain.sync.dto.OperationPayload;
import com.pharmasync.domain.sync.dto.SyncBatchRequest;
import com.pharmasync.domain.sync.dto.SyncBatchResponse;
import com.pharmasync.hq.dto.BatchResponse;
import com.pharmasync.hq.dto.CreateBatchRequest;
import com.pharmasync.hq.dto.CreateMedicineRequest;
import com.pharmasync.hq.dto.MedicineResponse;
import com.pharmasync.hq.service.BatchService;
import com.pharmasync.hq.service.CatalogueService;
import com.pharmasync.hq.service.SyncReplayService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.driver-class-name=org.postgresql.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class HeadOfficePostgresTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private CatalogueService catalogueService;

    @Autowired
    private BatchService batchService;

    @Autowired
    private SyncReplayService syncReplayService;

    @Test
    void shouldPersistCatalogueBatchesAndIdempotentSyncInPostgres16() {
        MedicineResponse med = catalogueService.createMedicine(new CreateMedicineRequest(
                "PG-SKU-1", "Loratadine", "Oradin", "10mg",
                DosageForm.TABLET, 10, 10, false, "DHAKA", new BigDecimal("4.00")));

        BatchResponse batch = batchService.createBatch(new CreateBatchRequest(
                null, med.id(), "BR-001", "PG-BATCH-1",
                LocalDate.now().plusDays(40), 25, new BigDecimal("2.50")));

        UUID opId = UUID.randomUUID();
        SyncBatchResponse sync = syncReplayService.processSyncBatch("test_branch_001", new SyncBatchRequest(
                "BR-001",
                0L,
                List.of(new OperationPayload(
                        opId, 100L, OperationType.SALE, med.id(), batch.id(),
                        -5, new BigDecimal("4.00"), Instant.now(), null))
        ));

        assertThat(sync.acknowledgedLogicalClock()).isEqualTo(100L);
        assertThat(sync.operationAcks()).hasSize(1);
        assertThat(sync.operationAcks().get(0).duplicate()).isFalse();

        assertThat(batchService.listExpiringBatches(90, PageRequest.of(0, 10)).getContent())
                .anySatisfy(b -> {
                    assertThat(b.id()).isEqualTo(batch.id());
                    assertThat(b.quantityOnHand()).isEqualTo(20);
                });
    }
}
