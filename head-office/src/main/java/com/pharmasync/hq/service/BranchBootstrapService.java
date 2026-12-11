package com.pharmasync.hq.service;

import com.pharmasync.domain.catalogue.DosageForm;
import com.pharmasync.hq.config.HqSecurityProperties;
import com.pharmasync.hq.domain.BranchEntity;
import com.pharmasync.hq.dto.CreateBatchRequest;
import com.pharmasync.hq.dto.CreateMedicineRequest;
import com.pharmasync.hq.dto.MedicineResponse;
import com.pharmasync.hq.repository.BranchRepository;
import com.pharmasync.hq.repository.MedicineRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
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

    private final HqSecurityProperties securityProperties;
    private final BranchRepository branchRepository;
    private final MedicineRepository medicineRepository;
    private final CatalogueService catalogueService;
    private final BatchService batchService;
    private final Clock clock;
    private final boolean seedDemoData;

    public BranchBootstrapService(
            HqSecurityProperties securityProperties,
            BranchRepository branchRepository,
            MedicineRepository medicineRepository,
            CatalogueService catalogueService,
            BatchService batchService,
            Clock clock,
            @Value("${pharmasync.hq.seed-demo:false}") boolean seedDemoData
    ) {
        this.securityProperties = securityProperties;
        this.branchRepository = branchRepository;
        this.medicineRepository = medicineRepository;
        this.catalogueService = catalogueService;
        this.batchService = batchService;
        this.clock = clock;
        this.seedDemoData = seedDemoData;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (HqSecurityProperties.BranchCredential cred : securityProperties.getBranches()) {
            branchRepository.findById(cred.getBranchId())
                    .orElseGet(() -> branchRepository.save(
                            new BranchEntity(cred.getBranchId(), cred.getBranchName(), cred.getRegionCode())));
        }

        if (seedDemoData && medicineRepository.count() == 0) {
            seedInitialCatalogueAndBatches();
        }
    }

    private void seedInitialCatalogueAndBatches() {
        MedicineResponse paracetamol = catalogueService.createMedicineWithId(
                UUID.nameUUIDFromBytes("MED-PARA-500".getBytes(StandardCharsets.UTF_8)),
                new CreateMedicineRequest(
                        "MED-PARA-500", "Paracetamol", "Napa", "500mg",
                        DosageForm.TABLET, 10, 10, false, "DHAKA", new BigDecimal("1.20")));

        MedicineResponse amoxicillin = catalogueService.createMedicineWithId(
                UUID.nameUUIDFromBytes("MED-AMOX-500".getBytes(StandardCharsets.UTF_8)),
                new CreateMedicineRequest(
                        "MED-AMOX-500", "Amoxicillin", "Moxacil", "500mg",
                        DosageForm.CAPSULE, 10, 10, true, "DHAKA", new BigDecimal("8.50")));

        MedicineResponse omeprazole = catalogueService.createMedicineWithId(
                UUID.nameUUIDFromBytes("MED-OMEP-20".getBytes(StandardCharsets.UTF_8)),
                new CreateMedicineRequest(
                        "MED-OMEP-20", "Omeprazole", "Seclo", "20mg",
                        DosageForm.CAPSULE, 10, 6, false, "DHAKA", new BigDecimal("6.00")));

        LocalDate today = LocalDate.now(clock);
        String primaryBranch = securityProperties.getBranches().get(0).getBranchId();

        batchService.createBatch(new CreateBatchRequest(
                UUID.fromString("11111111-1111-1111-1111-111111111101"),
                paracetamol.id(), primaryBranch, "PARA-2026-A",
                today.plusDays(45), 500, new BigDecimal("0.80")));

        batchService.createBatch(new CreateBatchRequest(
                UUID.fromString("11111111-1111-1111-1111-111111111102"),
                paracetamol.id(), primaryBranch, "PARA-2026-B",
                today.plusDays(240), 1000, new BigDecimal("0.80")));

        batchService.createBatch(new CreateBatchRequest(
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
                amoxicillin.id(), primaryBranch, "AMOX-2026-A",
                today.plusDays(120), 300, new BigDecimal("5.50")));

        batchService.createBatch(new CreateBatchRequest(
                UUID.fromString("33333333-3333-3333-3333-333333333301"),
                omeprazole.id(), primaryBranch, "OMEP-2026-A",
                today.plusDays(60), 250, new BigDecimal("4.00")));

        log.info("Seeded initial PharmaSync HQ demo catalogue and batches for branch {}", primaryBranch);
    }
}
