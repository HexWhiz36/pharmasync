package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.RecallAuditEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RecallAuditEntryRepository extends JpaRepository<RecallAuditEntryEntity, UUID> {
    List<RecallAuditEntryEntity> findByRecallId(UUID recallId);

    boolean existsByOpId(UUID opId);
}
