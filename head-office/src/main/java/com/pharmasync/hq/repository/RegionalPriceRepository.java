package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.RegionalPriceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RegionalPriceRepository extends JpaRepository<RegionalPriceEntity, UUID> {
    Optional<RegionalPriceEntity> findByMedicineIdAndRegionCode(UUID medicineId, String regionCode);

    List<RegionalPriceEntity> findByRegionCodeAndVersionClockGreaterThan(String regionCode, long versionClock);

    List<RegionalPriceEntity> findByMedicineIdInAndRegionCode(List<UUID> medicineIds, String regionCode);
}
