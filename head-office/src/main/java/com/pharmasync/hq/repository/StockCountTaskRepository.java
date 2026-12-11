package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.StockCountTaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StockCountTaskRepository extends JpaRepository<StockCountTaskEntity, UUID> {
    long countByStatus(String status);
}
