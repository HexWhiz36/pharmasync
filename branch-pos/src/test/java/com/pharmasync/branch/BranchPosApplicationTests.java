package com.pharmasync.branch;

import com.pharmasync.branch.domain.LocalBatchEntity;
import com.pharmasync.branch.domain.LocalMedicineEntity;
import com.pharmasync.branch.dto.PosReceiveRequest;
import com.pharmasync.branch.dto.PosReturnRequest;
import com.pharmasync.branch.dto.PosSaleRequest;
import com.pharmasync.branch.dto.PosSaleResponse;
import com.pharmasync.branch.dto.PosStockCountRequest;
import com.pharmasync.branch.dto.SyncStatusResponse;
import com.pharmasync.branch.repository.LocalBatchRepository;
import com.pharmasync.branch.repository.LocalMedicineRepository;
import com.pharmasync.branch.repository.OutboxOperationRepository;
import com.pharmasync.branch.service.PosOperationService;
import com.pharmasync.branch.service.SyncWorkerService;
import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.domain.catalogue.DosageForm;
import com.pharmasync.domain.hardware.ScannedBarcode;
import com.pharmasync.domain.sync.MissingPrescriptionException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BranchPosApplicationTests {

    @Autowired
    private PosOperationService posService;
    @Autowired
    private SyncWorkerService syncWorkerService;
    @Autowired
    private LocalMedicineRepository medicineRepository;
    @Autowired
    private LocalBatchRepository batchRepository;
    @Autowired
    private OutboxOperationRepository outboxRepository;

    @Test
    void shouldHandleOfflineFefoSaleReceiveReturnStockCountAndOutboxAtomically() {
        LocalMedicineEntity med = medicineRepository.save(new LocalMedicineEntity(
                UUID.randomUUID(), "MED-P1", "Paracetamol", "Napa", "500mg",
                DosageForm.TABLET, 10, 10, false, new BigDecimal("2.00"), true));

        LocalBatchEntity expired = batchRepository.save(new LocalBatchEntity(
                UUID.randomUUID(), med, "B-EXP", LocalDate.now().minusDays(2), BatchState.ACTIVE, 50));
        LocalBatchEntity early = batchRepository.save(new LocalBatchEntity(
                UUID.randomUUID(), med, "B-EARLY", LocalDate.now().plusDays(20), BatchState.ACTIVE, 8));
        LocalBatchEntity late = batchRepository.save(new LocalBatchEntity(
                UUID.randomUUID(), med, "B-LATE", LocalDate.now().plusDays(120), BatchState.ACTIVE, 30));

        // Sell 1 Strip (10 tablets) -> skips expired, takes 8 from early + 2 from late
        PosSaleResponse sale = posService.recordSale(new PosSaleRequest(
                med.getId(), "STRIP", 1, null, "Walk-in", null));

        assertThat(sale.totalBaseUnitsSold()).isEqualTo(10);
        assertThat(sale.totalAmount()).isEqualByComparingTo("20.00");
        assertThat(sale.allocations()).hasSize(2);
        assertThat(sale.outboxOpIds()).hasSize(2);
        assertThat(sale.printedReceipt()).contains("PHARMASYNC POS RECEIPT").contains("B-EARLY");

        assertThat(batchRepository.findById(expired.getId()).orElseThrow().getQuantityOnHand()).isEqualTo(50);
        assertThat(batchRepository.findById(early.getId()).orElseThrow().getQuantityOnHand()).isEqualTo(0);
        assertThat(batchRepository.findById(late.getId()).orElseThrow().getQuantityOnHand()).isEqualTo(28);

        posService.recordReturn(new PosReturnRequest(late.getId(), 2));
        posService.recordReceive(new PosReceiveRequest(null, med.getId(), "B-NEW", LocalDate.now().plusDays(200), 20));
        posService.recordStockCount(new PosStockCountRequest(late.getId(), 29));

        assertThat(outboxRepository.countBySyncedFalse()).isEqualTo(5);

        // HQ is offline (port 18080 closed) -> sync queues gracefully without throwing
        SyncStatusResponse status = syncWorkerService.syncNow();
        assertThat(status.pendingOperationsCount()).isEqualTo(5);
        assertThat(status.lastSyncError()).isNotBlank();
    }

    @Test
    void shouldStrictlyEnforcePrescriptionDetailsOnRxOnlySale() {
        LocalMedicineEntity rxMed = medicineRepository.save(new LocalMedicineEntity(
                UUID.randomUUID(), "MED-RX1", "Amoxicillin", "Moxacil", "500mg",
                DosageForm.CAPSULE, 10, 10, true, new BigDecimal("8.50"), true));
        batchRepository.save(new LocalBatchEntity(
                UUID.randomUUID(), rxMed, "RX-B1", LocalDate.now().plusDays(90), BatchState.ACTIVE, 40));

        assertThatThrownBy(() -> posService.recordSale(new PosSaleRequest(
                rxMed.getId(), "TABLET", 5, "", "Patient X", LocalDate.now())))
                .isInstanceOf(MissingPrescriptionException.class);

        PosSaleResponse ok = posService.recordSale(new PosSaleRequest(
                rxMed.getId(), "TABLET", 5, "BMDC-4421", "Patient X", LocalDate.now()));
        assertThat(ok.totalBaseUnitsSold()).isEqualTo(5);
    }

    @Test
    void shouldScanBarcodeViaMockAdapter() {
        ScannedBarcode scanned = posService.scanBarcode("MED-PARA-500|PARA-2026-A");
        assertThat(scanned.sku()).isEqualTo("MED-PARA-500");
        assertThat(scanned.batchNumber()).isEqualTo("PARA-2026-A");
    }
}
