package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.RecallEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecallRepository extends JpaRepository<RecallEntity, UUID> {
    Optional<RecallEntity> findByBatchId(UUID batchId);

    List<RecallEntity> findByVersionClockGreaterThan(long versionClock);
}
