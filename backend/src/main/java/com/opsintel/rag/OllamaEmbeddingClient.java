package com.opsintel.rag;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Calls local Ollama to turn text into a 768-dim embedding (nomic-embed-text).
 */
@Component
@Profile("!aws")
public class OllamaEmbeddingClient implements EmbeddingClient {

    private final RestClient restClient;
    private final String model;

    public OllamaEmbeddingClient(
            @Value("${opsintel.rag.ollama.base-url:http://localhost:11434}") String baseUrl,
            @Value("${opsintel.rag.ollama.model:nomic-embed-text}") String model) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.model = model;
    }

    @Override
    public float[] embed(String text) {
        String prompt = (text == null || text.isBlank()) ? "opsintel runbook query" : text.trim();
        Map<?, ?> response = restClient.post()
                .uri("/api/embeddings")
                .body(Map.of("model", model, "prompt", prompt))
                .retrieve()
                .body(Map.class);

        if (response == null || response.get("embedding") == null) {
            throw new IllegalStateException("Ollama returned no embedding. Is '" + model + "' pulled?");
        }

        @SuppressWarnings("unchecked")
        List<Number> values = (List<Number>) response.get("embedding");
        if (values.isEmpty()) {
            throw new IllegalStateException("Ollama returned an empty embedding vector for model '" + model + "'");
        }
        float[] vector = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            vector[i] = values.get(i).floatValue();
        }
        return vector;
    }
}
