package com.opsintel.rag;

import com.opsintel.rag.RunbookVectorStore.RunbookRecord;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * On startup: ensure pgvector schema, embed each runbook section with Ollama, store in Postgres.
 */
@Component
@Order(100)
public class RunbookIngestService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RunbookIngestService.class);
    private static final Pattern TEAM_PATTERN = Pattern.compile("(?im)^Team:\\s*(.+)$");
    private static final Pattern H1_PATTERN = Pattern.compile("(?m)^#\\s+(.+)$");

    private final RunbookVectorStore vectorStore;
    private final EmbeddingClient embeddingClient;

    public RunbookIngestService(RunbookVectorStore vectorStore, EmbeddingClient embeddingClient) {
        this.vectorStore = vectorStore;
        this.embeddingClient = embeddingClient;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            List<ParsedChunk> parsed = loadClasspathRunbooks();
            if (parsed.isEmpty()) {
                log.warn("No runbook markdown found under classpath:runbooks/");
                return;
            }

            vectorStore.ensureSchema();

            List<RunbookRecord> records = new ArrayList<>();
            for (ParsedChunk chunk : parsed) {
                float[] embedding = embeddingClient.embed(chunk.content());
                records.add(new RunbookRecord(
                        chunk.id(),
                        chunk.runbookId(),
                        chunk.title(),
                        chunk.section(),
                        chunk.team(),
                        chunk.content(),
                        embedding));
                log.info("Embedded runbook chunk {} ({} dims)", chunk.id(), embedding.length);
            }

            vectorStore.replaceAll(records);
            log.info("Ingested {} runbook chunks into pgvector runbook_chunks", records.size());
        } catch (Exception ex) {
            // Keep the API up for health/smoke even if Bedrock embed is account-blocked.
            log.error("Runbook ingest failed; continuing without RAG seed: {}", ex.getMessage());
        }
    }

    private List<ParsedChunk> loadClasspathRunbooks() throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:runbooks/*.md");
        List<ParsedChunk> chunks = new ArrayList<>();

        for (Resource resource : resources) {
            String filename = resource.getFilename();
            if (filename == null) {
                continue;
            }
            String runbookId = filename.replace(".md", "");
            String markdown = resource.getContentAsString(StandardCharsets.UTF_8);
            String team = extractTeam(markdown);
            String title = extractTitle(markdown, runbookId);

            for (Section section : splitSections(markdown)) {
                String id = slug(runbookId + "-" + section.heading());
                String content = title + "\n" + section.heading() + "\n" + section.body();
                chunks.add(new ParsedChunk(id, runbookId, title, section.heading(), team, content.trim()));
            }
        }
        return chunks;
    }

    private String extractTeam(String markdown) {
        Matcher matcher = TEAM_PATTERN.matcher(markdown);
        if (matcher.find()) {
            return matcher.group(1).trim().toLowerCase(Locale.ROOT);
        }
        return "platform";
    }

    private String extractTitle(String markdown, String fallback) {
        Matcher matcher = H1_PATTERN.matcher(markdown);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return fallback;
    }

    private List<Section> splitSections(String markdown) {
        String[] parts = markdown.split("(?m)(?=^##\\s+)");
        List<Section> sections = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.startsWith("## ")) {
                continue;
            }
            int newline = trimmed.indexOf('\n');
            String heading = newline < 0 ? trimmed.substring(3).trim() : trimmed.substring(3, newline).trim();
            String body = newline < 0 ? "" : trimmed.substring(newline + 1).trim();
            if (!body.isBlank()) {
                sections.add(new Section(heading, body));
            }
        }
        if (sections.isEmpty()) {
            sections.add(new Section("Overview", markdown));
        }
        return sections;
    }

    private String slug(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
    }

    private record Section(String heading, String body) {}

    private record ParsedChunk(
            String id,
            String runbookId,
            String title,
            String section,
            String team,
            String content) {}
}
