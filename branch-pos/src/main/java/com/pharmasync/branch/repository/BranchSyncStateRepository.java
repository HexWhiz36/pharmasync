package com.pharmasync.branch.repository;

import com.pharmasync.branch.domain.BranchSyncStateEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BranchSyncStateRepository extends JpaRepository<BranchSyncStateEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM BranchSyncStateEntity s WHERE s.id = :id")
    Optional<BranchSyncStateEntity> findByIdForUpdate(@Param("id") String id);
}
