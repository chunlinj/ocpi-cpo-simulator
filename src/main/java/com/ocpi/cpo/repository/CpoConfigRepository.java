package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.CpoConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Repository for CpoConfig entities.
 * Requirements: 1.1
 */
@Repository
public interface CpoConfigRepository extends JpaRepository<CpoConfig, UUID> {
}
