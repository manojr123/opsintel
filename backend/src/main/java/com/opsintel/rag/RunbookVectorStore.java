package com.opsintel.rag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RunbookVectorStore {

    private final JdbcTemplate jdbcTemplate;
    private final EmbeddingClient embeddingClient;
    private final int dimensions;
    private final int topK;

    public RunbookVectorStore(
            JdbcTemplate jdbcTemplate,
            EmbeddingClient embeddingClient,
            @Value("${opsintel.rag.dimensions:768}") int dimensions,
            @Value("${opsintel.rag.top-k:3}") int topK) {
        this.jdbcTemplate = jdbcTemplate;
        this.embeddingClient = embeddingClient;
        this.dimensions = dimensions;
        this.topK = topK;
    }

    public void ensureSchema() {
        jdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbcTemplate.execute("DROP TABLE IF EXISTS runbook_chunks");
        jdbcTemplate.execute("""
                CREATE TABLE runbook_chunks (
                    id VARCHAR(128) PRIMARY KEY,
                    runbook_id VARCHAR(128) NOT NULL,
                    title VARCHAR(512) NOT NULL,
                    section VARCHAR(256) NOT NULL,
                    team VARCHAR(64) NOT NULL,
                    content TEXT NOT NULL,
                    embedding vector(%d) NOT NULL
                )
                """.formatted(dimensions));
        jdbcTemplate.execute("""
                CREATE INDEX IF NOT EXISTS runbook_chunks_team_idx
                ON runbook_chunks (lower(team))
                """);
    }

    public void replaceAll(List<RunbookRecord> records) {
        jdbcTemplate.update("DELETE FROM runbook_chunks");
        for (RunbookRecord record : records) {
            String vectorLiteral = embeddingClient.toPgVectorLiteral(record.embedding());
            jdbcTemplate.update(
                    """
                    INSERT INTO runbook_chunks
                        (id, runbook_id, title, section, team, content, embedding)
                    VALUES (?, ?, ?, ?, ?, ?, CAST(? AS vector))
                    """,
                    record.id(),
                    record.runbookId(),
                    record.title(),
                    record.section(),
                    record.team(),
                    record.content(),
                    vectorLiteral);
        }
    }

    public List<Map<String, String>> search(String team, String serviceName, String query) {
        float[] queryEmbedding = embeddingClient.embed(buildQuestion(team, serviceName, query));
        if (queryEmbedding == null || queryEmbedding.length == 0) {
            return List.of();
        }
        String vectorLiteral = embeddingClient.toPgVectorLiteral(queryEmbedding);

        boolean filterTeam = team != null && !team.isBlank();
        String sql;
        Object[] args;
        if (filterTeam) {
            sql = """
                    SELECT id, runbook_id, title, section, team, content,
                           (1 - (embedding <=> CAST(? AS vector))) AS score
                    FROM runbook_chunks
                    WHERE lower(team) = lower(?)
                    ORDER BY embedding <=> CAST(? AS vector)
                    LIMIT ?
                    """;
            args = new Object[] {vectorLiteral, team.trim(), vectorLiteral, topK};
        } else {
            sql = """
                    SELECT id, runbook_id, title, section, team, content,
                           (1 - (embedding <=> CAST(? AS vector))) AS score
                    FROM runbook_chunks
                    ORDER BY embedding <=> CAST(? AS vector)
                    LIMIT ?
                    """;
            args = new Object[] {vectorLiteral, vectorLiteral, topK};
        }

        List<Map<String, String>> rows = jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("id", rs.getString("id"));
            row.put("runbookId", rs.getString("runbook_id"));
            row.put("title", rs.getString("title"));
            row.put("section", rs.getString("section"));
            row.put("team", rs.getString("team"));
            row.put("service", serviceName == null ? "" : serviceName);
            row.put("snippet", truncate(rs.getString("content"), 400));
            row.put("score", String.format(Locale.ROOT, "%.3f", rs.getDouble("score")));
            return row;
        }, args);

        // If team filter returned nothing, search all chunks.
        if (filterTeam && rows.isEmpty()) {
            return search(null, serviceName, query);
        }
        return rows;
    }

    private static String buildQuestion(String team, String serviceName, String query) {
        List<String> parts = new ArrayList<>();
        if (team != null && !team.isBlank()) {
            parts.add(team);
        }
        if (serviceName != null && !serviceName.isBlank()) {
            parts.add(serviceName);
        }
        if (query != null && !query.isBlank()) {
            parts.add(query);
        }
        return String.join(" ", parts);
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= max) {
            return normalized;
        }
        return normalized.substring(0, max - 3) + "...";
    }

    public record RunbookRecord(
            String id,
            String runbookId,
            String title,
            String section,
            String team,
            String content,
            float[] embedding) {}
}
