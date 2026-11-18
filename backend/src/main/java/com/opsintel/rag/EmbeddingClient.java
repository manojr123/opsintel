package com.opsintel.rag;

/**
 * Text → dense vector. Local: Ollama nomic-embed-text (768). AWS: Bedrock Titan (1024).
 */
public interface EmbeddingClient {

    float[] embed(String text);

    default String toPgVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
