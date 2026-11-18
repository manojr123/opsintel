package com.opsintel.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.opsintel.domain.Incident;
import com.opsintel.domain.InvestigationMetric;
import com.opsintel.orchestrator.IncidentOrchestrator;
import com.opsintel.repo.InvestigationMetricRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * One full investigate() to verify investigation_metrics is written.
 * Uses stub agents for a fast, deterministic smoke (tokens via char/4 estimate).
 * Requires Docker Postgres :5433. For live AI cost, run the API investigate and query the table.
 */
@SpringBootTest
@TestPropertySource(properties = "opsintel.mode=stub")
class InvestigationMetricsSmokeTest {

    private static final Logger log = LoggerFactory.getLogger(InvestigationMetricsSmokeTest.class);

    @Autowired
    private IncidentOrchestrator orchestrator;

    @Autowired
    private InvestigationMetricRepository metricRepository;

    @Test
    void investigate_persistsTokenMetrics() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("EOD batch connection timeouts (eval smoke)");
        incident.setServiceName("eod-batch");
        incident.setTeam("payments");
        incident.setDescription("End-of-day batch failed with Hikari pool timeouts.");
        incident.setRawLogs("HikariPool - Connection is not available");

        Incident created = orchestrator.create(incident);
        Incident investigated = orchestrator.investigate(created.getId());

        assertThat(investigated.getStatus().name()).isEqualTo("AWAITING_APPROVAL");

        List<InvestigationMetric> metrics =
                metricRepository.findByIncidentIdOrderByCreatedAtDesc(investigated.getId());
        assertThat(metrics).as("investigation_metrics row should exist after investigate").isNotEmpty();

        InvestigationMetric m = metrics.get(0);
        long totalTokens = m.getPromptTokens() + m.getCompletionTokens();
        assertThat(totalTokens)
                .as("prompt+completion tokens should be > 0 (API usage or char/4 fallback)")
                .isGreaterThan(0);
        assertThat(m.getDurationMs()).isGreaterThan(0);

        String line = String.format(
                Locale.ROOT,
                "avg ~%d tokens/investigation (~$%.6f Bedrock-equivalent); estimated=%s; durationMs=%d",
                totalTokens,
                m.getEstimatedUsd(),
                m.isEstimated(),
                m.getDurationMs());
        log.info("EVAL_COST {}", line);

        Path out = Path.of("target", "eval-summary.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(
                out,
                line + System.lineSeparator(),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
    }
}
