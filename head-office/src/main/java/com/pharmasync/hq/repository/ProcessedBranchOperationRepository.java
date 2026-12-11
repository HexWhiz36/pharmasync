package com.pharmasync.hq.repository;

import com.pharmasync.domain.sync.OperationType;
import com.pharmasync.hq.domain.ProcessedBranchOperationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ProcessedBranchOperationRepository extends JpaRepository<ProcessedBranchOperationEntity, UUID> {

    List<ProcessedBranchOperationEntity> findByOperationTypeAndOccurredAtAfter(
            OperationType operationType, Instant after);

    long countByBranchId(String branchId);
}
