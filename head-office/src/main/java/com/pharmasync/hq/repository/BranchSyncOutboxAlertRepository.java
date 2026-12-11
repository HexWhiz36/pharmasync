package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.BranchSyncOutboxAlertEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

public interface BranchSyncOutboxAlertRepository extends JpaRepository<BranchSyncOutboxAlertEntity, UUID> {
    long countByTargetBranchIdAndCreatedAtAfter(String targetBranchId, Instant after);

    long countByTargetBranchId(String targetBranchId);
}
