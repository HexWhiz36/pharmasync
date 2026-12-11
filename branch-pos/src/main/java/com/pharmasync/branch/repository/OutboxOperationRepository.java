package com.pharmasync.branch.repository;

import com.pharmasync.branch.domain.OutboxOperationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OutboxOperationRepository extends JpaRepository<OutboxOperationEntity, UUID> {
    List<OutboxOperationEntity> findBySyncedFalseOrderByLogicalClockAsc(Pageable pageable);

    long countBySyncedFalse();

    Page<OutboxOperationEntity> findAllByOrderByLogicalClockDesc(Pageable pageable);
}
