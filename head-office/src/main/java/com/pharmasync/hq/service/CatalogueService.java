package com.pharmasync.hq.service;

import com.pharmasync.domain.catalogue.PackHierarchy;
import com.pharmasync.hq.domain.MedicineEntity;
import com.pharmasync.hq.domain.PriceChangedEvent;
import com.pharmasync.hq.domain.RegionalPriceEntity;
import com.pharmasync.hq.dto.CreateMedicineRequest;
import com.pharmasync.hq.dto.MedicineResponse;
import com.pharmasync.hq.dto.UpdatePriceRequest;
import com.pharmasync.hq.repository.MedicineRepository;
import com.pharmasync.hq.repository.RegionalPriceRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CatalogueService {

    private final MedicineRepository medicineRepository;
    private final RegionalPriceRepository priceRepository;
    private final HqClockService clockService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public CatalogueService(
            MedicineRepository medicineRepository,
            RegionalPriceRepository priceRepository,
            HqClockService clockService,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.medicineRepository = medicineRepository;
        this.priceRepository = priceRepository;
        this.clockService = clockService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public MedicineResponse createMedicine(CreateMedicineRequest request) {
        return createMedicineWithId(UUID.randomUUID(), request);
    }

    @Transactional
    public MedicineResponse createMedicineWithId(UUID medicineId, CreateMedicineRequest request) {
        if (medicineRepository.findBySku(request.sku().trim()).isPresent()) {
            throw new IllegalArgumentException("Medicine SKU already exists: " + request.sku());
        }
        // Validate Composite pack hierarchy invariants
        PackHierarchy hierarchy = PackHierarchy.of(request.unitsPerStrip(), request.stripsPerBox());
        long nextClock = clockService.nextClock();
        Instant now = clock.instant();

        MedicineEntity medicine = new MedicineEntity(
                medicineId,
                request.sku().trim(),
                request.genericName().trim(),
                request.brandName().trim(),
                request.strength().trim(),
                request.dosageForm(),
                request.unitsPerStrip(),
                request.stripsPerBox(),
                request.prescriptionOnly(),
                nextClock,
                now
        );
        medicineRepository.save(medicine);

        RegionalPriceEntity price = new RegionalPriceEntity(
                UUID.randomUUID(),
                medicine,
                request.defaultRegionCode().trim().toUpperCase(),
                request.defaultUnitPrice(),
                nextClock,
                now
        );
        priceRepository.save(price);

        return toResponse(medicine, Map.of(price.getRegionCode(), price.getUnitPrice()), hierarchy);
    }

    @Transactional
    public MedicineResponse updateRegionalPrice(UUID medicineId, UpdatePriceRequest request) {
        MedicineEntity medicine = medicineRepository.findById(medicineId)
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found: " + medicineId));

        String region = request.regionCode().trim().toUpperCase();
        long nextClock = clockService.nextClock();
        Instant now = clock.instant();

        RegionalPriceEntity price = priceRepository.findByMedicineIdAndRegionCode(medicineId, region)
                .orElseGet(() -> new RegionalPriceEntity(
                        UUID.randomUUID(), medicine, region, request.unitPrice(), nextClock, now));

        price.setUnitPrice(request.unitPrice());
        price.setVersionClock(nextClock);
        price.setUpdatedAt(now);
        priceRepository.save(price);

        medicine.setVersionClock(nextClock);
        medicine.setUpdatedAt(now);
        medicineRepository.save(medicine);

        eventPublisher.publishEvent(new PriceChangedEvent(
                medicine.getId(),
                medicine.getSku(),
                region,
                request.unitPrice(),
                nextClock,
                now
        ));

        return toResponse(medicine, loadRegionalPrices(medicineId), medicine.toPackHierarchy());
    }

    @Transactional(readOnly = true)
    public Page<MedicineResponse> listMedicines(Pageable pageable) {
        return medicineRepository.findByActiveTrue(pageable)
                .map(med -> toResponse(med, loadRegionalPrices(med.getId()), med.toPackHierarchy()));
    }

    private Map<String, BigDecimal> loadRegionalPrices(UUID medicineId) {
        Map<String, BigDecimal> prices = new LinkedHashMap<>();
        List<RegionalPriceEntity> entries = priceRepository.findAll().stream()
                .filter(p -> p.getMedicine().getId().equals(medicineId))
                .toList();
        for (RegionalPriceEntity entry : entries) {
            prices.put(entry.getRegionCode(), entry.getUnitPrice());
        }
        return prices;
    }

    private MedicineResponse toResponse(
            MedicineEntity med,
            Map<String, BigDecimal> prices,
            PackHierarchy hierarchy
    ) {
        return new MedicineResponse(
                med.getId(),
                med.getSku(),
                med.getGenericName(),
                med.getBrandName(),
                med.getStrength(),
                med.getDosageForm(),
                med.getUnitsPerStrip(),
                med.getStripsPerBox(),
                hierarchy.box().toBaseUnits(),
                med.isPrescriptionOnly(),
                med.isActive(),
                med.getVersionClock(),
                med.getUpdatedAt(),
                prices
        );
    }
}
