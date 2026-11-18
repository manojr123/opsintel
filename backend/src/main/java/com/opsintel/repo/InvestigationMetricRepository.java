package com.opsintel.repo;

import com.opsintel.domain.InvestigationMetric;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvestigationMetricRepository extends JpaRepository<InvestigationMetric, UUID> {

    List<InvestigationMetric> findByIncidentIdOrderByCreatedAtDesc(UUID incidentId);
}
