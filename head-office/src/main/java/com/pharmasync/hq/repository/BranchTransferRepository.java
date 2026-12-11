package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.BranchTransferEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BranchTransferRepository extends JpaRepository<BranchTransferEntity, UUID> {
    List<BranchTransferEntity> findByTargetBranchIdAndVersionClockGreaterThan(String targetBranchId, long versionClock);

    long countByDiscrepancyFlaggedTrue();
}
