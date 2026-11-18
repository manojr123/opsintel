package com.opsintel.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;

/**
 * Amazon Titan Text Embeddings V2 via Bedrock (default 1024 dims in ap-southeast-2).
 */
@Component
@Profile("aws")
public class BedrockEmbeddingClient implements EmbeddingClient {

    private final BedrockRuntimeClient bedrock;
    private final ObjectMapper objectMapper;
    private final String modelId;
    private final int dimensions;

    public BedrockEmbeddingClient(
            BedrockRuntimeClient bedrock,
            ObjectMapper objectMapper,
            @Value("${opsintel.rag.bedrock.model-id:amazon.titan-embed-text-v2:0}") String modelId,
            @Value("${opsintel.rag.dimensions:1024}") int dimensions) {
        this.bedrock = bedrock;
        this.objectMapper = objectMapper;
        this.modelId = modelId;
        this.dimensions = dimensions;
    }

    @Override
    public float[] embed(String text) {
        String prompt = (text == null || text.isBlank()) ? "opsintel runbook query" : text.trim();
        try {
            String body = objectMapper.writeValueAsString(java.util.Map.of(
                    "inputText", prompt,
                    "dimensions", dimensions,
                    "normalize", true));
            InvokeModelResponse response = bedrock.invokeModel(InvokeModelRequest.builder()
                    .modelId(modelId)
                    .contentType("application/json")
                    .accept("application/json")
                    .body(SdkBytes.fromString(body, StandardCharsets.UTF_8))
                    .build());
            JsonNode root = objectMapper.readTree(response.body().asByteArray());
            JsonNode embedding = root.get("embedding");
            if (embedding == null || !embedding.isArray() || embedding.isEmpty()) {
                throw new IllegalStateException("Bedrock Titan returned no embedding for model " + modelId);
            }
            float[] vector = new float[embedding.size()];
            for (int i = 0; i < embedding.size(); i++) {
                vector[i] = (float) embedding.get(i).asDouble();
            }
            return vector;
        } catch (Exception ex) {
            throw new IllegalStateException("Bedrock embedding failed: " + ex.getMessage(), ex);
        }
    }
}
