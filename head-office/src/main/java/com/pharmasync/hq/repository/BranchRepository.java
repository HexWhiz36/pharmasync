package com.pharmasync.hq.repository;

import com.pharmasync.hq.domain.BranchEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BranchRepository extends JpaRepository<BranchEntity, String> {
    List<BranchEntity> findByRegionCode(String regionCode);
}
