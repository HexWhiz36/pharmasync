package com.pharmasync.branch.repository;

import com.pharmasync.branch.domain.ReceiptRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReceiptRecordRepository extends JpaRepository<ReceiptRecordEntity, UUID> {
    Page<ReceiptRecordEntity> findAllByOrderByIssuedAtDesc(Pageable pageable);
}
