package com.pharmasync.branch.service;

import com.pharmasync.branch.config.BranchProperties;
import com.pharmasync.branch.domain.BranchSyncStateEntity;
import com.pharmasync.branch.domain.LocalBatchEntity;
import com.pharmasync.branch.domain.LocalMedicineEntity;
import com.pharmasync.branch.repository.BranchSyncStateRepository;
import com.pharmasync.branch.repository.LocalBatchRepository;
import com.pharmasync.branch.repository.LocalMedicineRepository;
import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.domain.catalogue.DosageForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Component
public class BranchBootstrapService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BranchBootstrapService.class);

    private final BranchProperties properties;
    private final BranchSyncStateRepository syncStateRepository;
    private final LocalMedicineRepository medicineRepository;
    private final LocalBatchRepository batchRepository;
    private final Clock clock;

    public BranchBootstrapService(
            BranchProperties properties,
            BranchSyncStateRepository syncStateRepository,
            LocalMedicineRepository medicineRepository,
            LocalBatchRepository batchRepository,
            Clock clock
    ) {
        this.properties = properties;
        this.syncStateRepository = syncStateRepository;
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        syncStateRepository.findById(BranchSyncStateEntity.SINGLETON_ID)
                .orElseGet(() -> syncStateRepository.save(new BranchSyncStateEntity()));

        if (properties.isSeedDemo()
                && "BR-001".equals(properties.getBranchId())
                && medicineRepository.count() == 0) {
            seedInitialOfflineCatalogue();
        }
    }

    private void seedInitialOfflineCatalogue() {
        LocalMedicineEntity para = medicineRepository.save(new LocalMedicineEntity(
                UUID.nameUUIDFromBytes("MED-PARA-500".getBytes(StandardCharsets.UTF_8)),
                "MED-PARA-500", "Paracetamol", "Napa", "500mg",
                DosageForm.TABLET, 10, 10, false, new BigDecimal("1.20"), true));

        LocalMedicineEntity amox = medicineRepository.save(new LocalMedicineEntity(
                UUID.nameUUIDFromBytes("MED-AMOX-500".getBytes(StandardCharsets.UTF_8)),
                "MED-AMOX-500", "Amoxicillin", "Moxacil", "500mg",
                DosageForm.CAPSULE, 10, 10, true, new BigDecimal("8.50"), true));

        LocalMedicineEntity omep = medicineRepository.save(new LocalMedicineEntity(
                UUID.nameUUIDFromBytes("MED-OMEP-20".getBytes(StandardCharsets.UTF_8)),
                "MED-OMEP-20", "Omeprazole", "Seclo", "20mg",
                DosageForm.CAPSULE, 10, 6, false, new BigDecimal("6.00"), true));

        LocalDate today = LocalDate.now(clock);
        batchRepository.save(new LocalBatchEntity(
                UUID.fromString("11111111-1111-1111-1111-111111111101"),
                para, "PARA-2026-A", today.plusDays(45), BatchState.ACTIVE, 500));

        batchRepository.save(new LocalBatchEntity(
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
                amox, "AMOX-2026-A", today.plusDays(120), BatchState.ACTIVE, 300));

        batchRepository.save(new LocalBatchEntity(
                UUID.fromString("33333333-3333-3333-3333-333333333301"),
                omep, "OMEP-2026-A", today.plusDays(60), BatchState.ACTIVE, 250));

        log.info("Seeded offline branch catalogue & batches for {}", properties.getBranchId());
    }
}
