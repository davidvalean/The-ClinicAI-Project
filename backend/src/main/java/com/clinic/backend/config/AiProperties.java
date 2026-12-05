package com.clinic.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

// Settings read from application.properties (keys starting with "ai.").
// The real API key comes from the AI_API_KEY environment variable and is never committed.
@ConfigurationProperties(prefix = "ai")
public record AiProperties(
        String apiKey,
        String baseUrl,
        String model,
        // Only for reasoning models such as openai/gpt-oss-*: "low", "medium" or "high".
        // Leave it empty for models that do not support it, otherwise Groq rejects the request.
        String reasoningEffort,
        Duration timeout,
        int historySize,
        // How many messages a patient may send to the assistant per day (0 or less = no limit).
        int dailyMessageLimit
) {
    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    public boolean hasReasoningEffort() {
        return reasoningEffort != null && !reasoningEffort.isBlank();
    }
}
