package com.pharmasync.hq;

import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.domain.catalogue.DosageForm;
import com.pharmasync.domain.sync.OperationType;
import com.pharmasync.domain.sync.RxDetails;
import com.pharmasync.domain.sync.dto.OperationPayload;
import com.pharmasync.domain.sync.dto.SyncBatchRequest;
import com.pharmasync.domain.sync.dto.SyncBatchResponse;
import com.pharmasync.hq.dto.BatchResponse;
import com.pharmasync.hq.dto.CreateBatchRequest;
import com.pharmasync.hq.dto.CreateMedicineRequest;
import com.pharmasync.hq.dto.DispatchTransferRequest;
import com.pharmasync.hq.dto.IssueRecallRequest;
import com.pharmasync.hq.dto.MedicineResponse;
import com.pharmasync.hq.dto.RecallReportItem;
import com.pharmasync.hq.dto.ReceiveTransferRequest;
import com.pharmasync.hq.dto.TransferResponse;
import com.pharmasync.hq.dto.UpdatePriceRequest;
import com.pharmasync.hq.repository.BranchSyncOutboxAlertRepository;
import com.pharmasync.hq.service.BatchService;
import com.pharmasync.hq.service.CatalogueService;
import com.pharmasync.hq.service.RecallService;
import com.pharmasync.hq.service.ReorderingService;
import com.pharmasync.hq.service.ReportService;
import com.pharmasync.hq.service.SyncReplayService;
import com.pharmasync.hq.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class HeadOfficeApplicationTests {

    @Autowired
    private CatalogueService catalogueService;
    @Autowired
    private BatchService batchService;
    @Autowired
    private RecallService recallService;
    @Autowired
    private TransferService transferService;
    @Autowired
    private SyncReplayService syncReplayService;
    @Autowired
    private ReorderingService reorderingService;
    @Autowired
    private ReportService reportService;
    @Autowired
    private BranchSyncOutboxAlertRepository alertRepository;

    @Test
    void shouldProcessSyncIdempotentlyAndTriggerObserverAndConflictRules() {
        MedicineResponse med = catalogueService.createMedicine(new CreateMedicineRequest(
                "SKU-TEST-1", "Azithromycin", "Zimax", "500mg",
                DosageForm.TABLET, 6, 5, true, "DHAKA", new BigDecimal("35.00")));

        BatchResponse batch = batchService.createBatch(new CreateBatchRequest(
                null, med.id(), "BR-001", "BATCH-Z1",
                LocalDate.now().plusDays(120), 10, new BigDecimal("22.00")));

        // Price changed centrally -> Observer queues alert for DHAKA branch
        catalogueService.updateRegionalPrice(med.id(), new UpdatePriceRequest("DHAKA", new BigDecimal("40.00")));
        assertThat(alertRepository.countByTargetBranchId("BR-001")).isGreaterThanOrEqualTo(1);

        // Recall issued -> Observer queues recall alert
        RecallReportItem recall = recallService.issueRecall(
                new IssueRecallRequest(batch.id(), "Potency deviation", "qa_lead"));
        assertThat(recall.batchNumber()).isEqualTo("BATCH-Z1");

        // Offline sale occurred at old price (35.00), pushes stock below zero (-2), and occurred after recall
        UUID opId = UUID.randomUUID();
        SyncBatchRequest syncReq = new SyncBatchRequest(
                "BR-001",
                0L,
                List.of(new OperationPayload(
                        opId, 1L, OperationType.SALE, med.id(), batch.id(),
                        -12, new BigDecimal("35.00"), Instant.now().plusSeconds(5),
                        new RxDetails("BMDC-9988", "Tariqul Islam", LocalDate.now())
                ))
        );

        SyncBatchResponse first = syncReplayService.processSyncBatch("test_branch_001", syncReq);
        assertThat(first.operationAcks()).hasSize(1);
        assertThat(first.operationAcks().get(0).accepted()).isTrue();
        assertThat(first.operationAcks().get(0).duplicate()).isFalse();
        assertThat(first.operationAcks().get(0).conflictSummaries()).hasSize(3);
        assertThat(first.catalogueUpdates()).isNotEmpty();
        assertThat(first.recallUpdates()).hasSize(1);

        // Replay same opId -> idempotent duplicate ack
        SyncBatchResponse second = syncReplayService.processSyncBatch("test_branch_001", syncReq);
        assertThat(second.operationAcks().get(0).duplicate()).isTrue();

        assertThat(reportService.getPriceVariances(PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(reportService.getStockCountTasks(PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(reportService.getPrescriptionRegister(PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(reorderingService.calculateSuggestions(PageRequest.of(0, 10)).getTotalElements()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void shouldFlagTransferDiscrepancyOnReceipt() {
        MedicineResponse med = catalogueService.createMedicine(new CreateMedicineRequest(
                "SKU-TR-1", "Metformin", "Comet", "500mg",
                DosageForm.TABLET, 10, 10, false, "DHAKA", new BigDecimal("2.50")));

        BatchResponse batch = batchService.createBatch(new CreateBatchRequest(
                null, med.id(), "BR-001", "BATCH-M1",
                LocalDate.now().plusDays(180), 100, new BigDecimal("1.50")));

        TransferResponse dispatched = transferService.dispatch(
                new DispatchTransferRequest("BR-001", "BR-002", batch.id(), 40));
        assertThat(dispatched.status().name()).isEqualTo("DISPATCHED");

        TransferResponse inTransit = transferService.markInTransit(dispatched.id());
        assertThat(inTransit.status().name()).isEqualTo("IN_TRANSIT");

        TransferResponse received = transferService.receive(dispatched.id(), new ReceiveTransferRequest(37));
        assertThat(received.status().name()).isEqualTo("RECEIVED");
        assertThat(received.discrepancyFlagged()).isTrue();
        assertThat(received.discrepancyQty()).isEqualTo(-3);
        assertThat(batchService.listBatches(PageRequest.of(0, 10)).getContent())
                .anySatisfy(b -> assertThat(b.state()).isEqualTo(BatchState.ACTIVE));
    }
}
