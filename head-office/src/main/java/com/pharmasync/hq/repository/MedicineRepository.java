package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.MedicineEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicineRepository extends JpaRepository<MedicineEntity, UUID> {
    Optional<MedicineEntity> findBySku(String sku);

    Page<MedicineEntity> findByActiveTrue(Pageable pageable);

    List<MedicineEntity> findByVersionClockGreaterThan(long versionClock);
}
