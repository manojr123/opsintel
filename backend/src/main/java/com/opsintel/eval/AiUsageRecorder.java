package com.opsintel.eval;

import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Thread-local accumulator for prompt/completion tokens across the three agent calls
 * in one investigate() run. Ollama often returns zeros — we fall back to ~chars/4.
 */
@Component
public class AiUsageRecorder {

    private static final class Acc {
        long promptTokens;
        long completionTokens;
        boolean estimated;
        long startedAtMs;
    }

    private final ThreadLocal<Acc> current = new ThreadLocal<>();
    private final double promptPer1mUsd;
    private final double completionPer1mUsd;

    public AiUsageRecorder(
            @Value("${opsintel.eval.cost.prompt-per-1m-usd:0.003}") double promptPer1mUsd,
            @Value("${opsintel.eval.cost.completion-per-1m-usd:0.015}") double completionPer1mUsd) {
        this.promptPer1mUsd = promptPer1mUsd;
        this.completionPer1mUsd = completionPer1mUsd;
    }

    public void begin() {
        Acc acc = new Acc();
        acc.startedAtMs = System.currentTimeMillis();
        current.set(acc);
    }

    public void clear() {
        current.remove();
    }

    public void record(ChatResponse response, String promptText, String completionHint) {
        Acc acc = current.get();
        if (acc == null) {
            return;
        }

        long prompt = 0;
        long completion = 0;
        if (response != null && response.getMetadata() != null && response.getMetadata().getUsage() != null) {
            Usage usage = response.getMetadata().getUsage();
            if (usage.getPromptTokens() != null) {
                prompt = usage.getPromptTokens();
            }
            if (usage.getCompletionTokens() != null) {
                completion = usage.getCompletionTokens();
            }
        }

        if (prompt <= 0 && promptText != null) {
            prompt = Math.max(1, promptText.length() / 4);
            acc.estimated = true;
        }
        if (completion <= 0 && completionHint != null) {
            completion = Math.max(1, completionHint.length() / 4);
            acc.estimated = true;
        }

        acc.promptTokens += prompt;
        acc.completionTokens += completion;
    }

    public Snapshot snapshot() {
        Acc acc = current.get();
        if (acc == null) {
            return new Snapshot(0, 0, 0, false, 0.0);
        }
        long durationMs = Math.max(0, System.currentTimeMillis() - acc.startedAtMs);
        double usd = (acc.promptTokens / 1_000_000.0) * promptPer1mUsd
                + (acc.completionTokens / 1_000_000.0) * completionPer1mUsd;
        return new Snapshot(acc.promptTokens, acc.completionTokens, durationMs, acc.estimated, usd);
    }

    public record Snapshot(
            long promptTokens,
            long completionTokens,
            long durationMs,
            boolean estimated,
            double estimatedUsd) {}
}
