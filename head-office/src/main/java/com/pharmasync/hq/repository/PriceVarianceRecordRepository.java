package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.PriceVarianceRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PriceVarianceRecordRepository extends JpaRepository<PriceVarianceRecordEntity, UUID> {
    boolean existsByOpId(UUID opId);
}
