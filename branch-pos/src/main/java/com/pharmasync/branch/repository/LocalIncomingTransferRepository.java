package com.pharmasync.branch.repository;

import com.pharmasync.branch.domain.LocalIncomingTransferEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface LocalIncomingTransferRepository extends JpaRepository<LocalIncomingTransferEntity, UUID> {
}
