package com.pharmasync.branch.repository;

import com.pharmasync.branch.domain.LocalMedicineEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LocalMedicineRepository extends JpaRepository<LocalMedicineEntity, UUID> {
    Optional<LocalMedicineEntity> findBySku(String sku);

    Page<LocalMedicineEntity> findByActiveTrue(Pageable pageable);
}
