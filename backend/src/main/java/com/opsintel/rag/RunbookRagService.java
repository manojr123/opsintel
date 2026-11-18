package com.opsintel.rag;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class RunbookRagService {

    private final RunbookVectorStore vectorStore;

    public RunbookRagService(RunbookVectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Embed the incident question with Ollama, then rank runbook chunks with pgvector cosine distance.
     */
    public List<Map<String, String>> retrieve(String team, String serviceName, String query) {
        return vectorStore.search(team, serviceName, query);
    }
}
