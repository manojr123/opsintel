package com.opsintel.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsintel.rag.RunbookRagService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

/**
 * Step 5 RAG recall@3 against golden incidents.
 * Requires Docker Postgres :5433 + Ollama with nomic-embed-text.
 */
@SpringBootTest
class RagRecallEvalTest {

    private static final Logger log = LoggerFactory.getLogger(RagRecallEvalTest.class);

    @Autowired
    private RunbookRagService ragService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void recallAt3_forGoldenIncidents() throws Exception {
        List<GoldenIncident> golden = objectMapper.readValue(
                new ClassPathResource("golden/incidents.json").getInputStream(),
                new TypeReference<>() {});

        assertThat(golden).hasSizeGreaterThanOrEqualTo(8);

        int hits = 0;
        List<String> misses = new ArrayList<>();
        for (GoldenIncident g : golden) {
            String query = String.join(" ", g.title(), g.description(), g.rawLogs());
            List<Map<String, String>> results = ragService.retrieve(g.team(), g.serviceName(), query);
            boolean found = results.stream()
                    .map(r -> r.getOrDefault("runbookId", ""))
                    .anyMatch(id -> g.expectedRunbookId().equalsIgnoreCase(id));
            if (found) {
                hits++;
            } else {
                misses.add(g.id() + " expected=" + g.expectedRunbookId()
                        + " got=" + results.stream().map(r -> r.get("runbookId")).toList());
            }
        }

        double recall = hits / (double) golden.size();
        String summary = String.format(
                Locale.ROOT,
                "RAG recall@3 = %d/%d (%.2f)",
                hits,
                golden.size(),
                recall);
        log.info("EVAL_SUMMARY {}", summary);
        if (!misses.isEmpty()) {
            log.warn("EVAL misses: {}", misses);
        }

        Path out = Path.of("target", "eval-summary.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(
                out,
                summary + System.lineSeparator(),
                StandardCharsets.UTF_8);

        assertThat(recall)
                .as("RAG recall@3 should be at least 0.75; misses=%s", misses)
                .isGreaterThanOrEqualTo(0.75);
    }
}
