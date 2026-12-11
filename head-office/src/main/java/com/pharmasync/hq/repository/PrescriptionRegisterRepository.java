package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.PrescriptionRegisterEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PrescriptionRegisterRepository extends JpaRepository<PrescriptionRegisterEntity, UUID> {
    boolean existsByOpId(UUID opId);
}
