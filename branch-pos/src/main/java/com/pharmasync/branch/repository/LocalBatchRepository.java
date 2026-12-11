package com.pharmasync.branch.repository;

import com.pharmasync.branch.domain.LocalBatchEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LocalBatchRepository extends JpaRepository<LocalBatchEntity, UUID> {

    List<LocalBatchEntity> findByMedicineId(UUID medicineId);

    List<LocalBatchEntity> findByMedicineIdAndBatchNumber(UUID medicineId, String batchNumber);

    @Query(value = """
            SELECT b FROM LocalBatchEntity b
            JOIN FETCH b.medicine
            """,
            countQuery = "SELECT COUNT(b) FROM LocalBatchEntity b")
    Page<LocalBatchEntity> findAllWithMedicine(Pageable pageable);

    @Query(value = """
            SELECT b FROM LocalBatchEntity b
            JOIN FETCH b.medicine
            WHERE b.expiryDate <= :cutoffDate AND b.quantityOnHand > 0
            """,
            countQuery = """
            SELECT COUNT(b) FROM LocalBatchEntity b
            WHERE b.expiryDate <= :cutoffDate AND b.quantityOnHand > 0
            """)
    Page<LocalBatchEntity> findExpiringBatches(@Param("cutoffDate") LocalDate cutoffDate, Pageable pageable);
}
