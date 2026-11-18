package com.opsintel.repo;

import com.opsintel.domain.RemediationExecution;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RemediationExecutionRepository extends JpaRepository<RemediationExecution, UUID> {

    Optional<RemediationExecution> findByIncidentIdAndIdempotencyKey(UUID incidentId, String idempotencyKey);
}
