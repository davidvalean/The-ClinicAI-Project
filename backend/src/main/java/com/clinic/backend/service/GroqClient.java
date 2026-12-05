package com.clinic.backend.service;

import com.clinic.backend.config.AiProperties;
import com.clinic.backend.exception.AiUnavailableException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

// Calls the Groq chat completions API. Groq is OpenAI-compatible, so the request and response
// have the same shape as OpenAI's: POST {baseUrl}/chat/completions with a "messages" list.
@Slf4j
@Component
public class GroqClient implements LlmClient {

    private static final double TEMPERATURE = 0.3;
    // Reasoning models spend part of this budget on "thinking" before the answer,
    // so it has to be much larger than the answer itself.
    private static final int MAX_TOKENS = 2048;

    private final RestClient restClient;
    private final AiProperties properties;

    public GroqClient(@Qualifier("llmRestClient") RestClient restClient, AiProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    @Override
    public String complete(List<Message> messages) {
        if (!properties.hasApiKey()) {
            throw new AiUnavailableException("The AI assistant is not configured (missing API key).");
        }

        // response_format json_object makes the model always answer with a valid JSON object.
        ChatRequest request = new ChatRequest(
                properties.model(), messages, TEMPERATURE, MAX_TOKENS, Map.of("type", "json_object"),
                properties.hasReasoningEffort() ? properties.reasoningEffort() : null);

        ChatResponse response;
        try {
            response = restClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ChatResponse.class);
        } catch (RestClientResponseException ex) {
            // 401 = wrong key, 429 = free-tier rate limit reached, 5xx = Groq is down.
            log.warn("Groq returned HTTP {}: {}", ex.getStatusCode().value(), ex.getResponseBodyAsString());
            throw new AiUnavailableException("The AI assistant is not available right now. Please try again later.");
        } catch (RestClientException ex) {
            // Timeout, no internet, unreadable response...
            log.warn("Groq call failed: {}", ex.getMessage());
            throw new AiUnavailableException("The AI assistant is not available right now. Please try again later.");
        }

        if (response == null || response.choices() == null || response.choices().isEmpty()
                || response.choices().get(0).message() == null) {
            throw new AiUnavailableException("The AI assistant sent an empty reply. Please try again.");
        }
        return response.choices().get(0).message().content();
    }

    // ---------- Request / response bodies of the Groq (OpenAI-compatible) API ----------

    record ChatRequest(
            String model,
            List<Message> messages,
            double temperature,
            @JsonProperty("max_completion_tokens") int maxTokens,
            @JsonProperty("response_format") Map<String, String> responseFormat,
            // Left out of the JSON when null, because non-reasoning models reject this field.
            @JsonProperty("reasoning_effort") @JsonInclude(JsonInclude.Include.NON_NULL) String reasoningEffort
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatResponse(List<Choice> choices) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Message message) {
    }
}
