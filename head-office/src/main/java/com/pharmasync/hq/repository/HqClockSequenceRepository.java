package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.HqClockSequenceEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface HqClockSequenceRepository extends JpaRepository<HqClockSequenceEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM HqClockSequenceEntity c WHERE c.seqName = :seqName")
    Optional<HqClockSequenceEntity> findBySeqNameForUpdate(@Param("seqName") String seqName);
}
