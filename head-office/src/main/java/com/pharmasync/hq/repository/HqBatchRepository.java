package com.pharmasync.hq.repository;

import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.hq.domain.HqBatchEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HqBatchRepository extends JpaRepository<HqBatchEntity, UUID> {

    @Query(value = """
            SELECT b FROM HqBatchEntity b
            JOIN FETCH b.medicine
            JOIN FETCH b.branch
            WHERE b.expiryDate <= :cutoffDate AND b.quantityOnHand > 0
            """,
            countQuery = """
            SELECT COUNT(b) FROM HqBatchEntity b
            WHERE b.expiryDate <= :cutoffDate AND b.quantityOnHand > 0
            """)
    Page<HqBatchEntity> findExpiringBatches(@Param("cutoffDate") LocalDate cutoffDate, Pageable pageable);

    @Query("""
            SELECT b FROM HqBatchEntity b
            JOIN FETCH b.medicine
            JOIN FETCH b.branch
            WHERE b.expiryDate <= :cutoffDate AND b.quantityOnHand > 0
            """)
    List<HqBatchEntity> findAllExpiringBatches(@Param("cutoffDate") LocalDate cutoffDate);

    @Query(value = """
            SELECT b FROM HqBatchEntity b
            JOIN FETCH b.medicine
            JOIN FETCH b.branch
            """,
            countQuery = "SELECT COUNT(b) FROM HqBatchEntity b")
    Page<HqBatchEntity> findAllWithDetails(Pageable pageable);

    List<HqBatchEntity> findByBranchBranchIdAndMedicineId(String branchId, UUID medicineId);

    Optional<HqBatchEntity> findByBranchBranchIdAndMedicineIdAndBatchNumber(String branchId, UUID medicineId, String batchNumber);

    List<HqBatchEntity> findByBatchNumberAndMedicineId(String batchNumber, UUID medicineId);

    List<HqBatchEntity> findByState(BatchState state);
}
