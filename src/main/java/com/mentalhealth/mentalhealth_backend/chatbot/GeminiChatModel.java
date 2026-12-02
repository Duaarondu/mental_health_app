package com.mentalhealth.mentalhealth_backend.chatbot;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Talks to Google's Gemini API (generateContent).
 *
 * Settings (environment variables):
 *   GEMINI_API_KEY  key from Google AI Studio; keep it in Secret Manager, never in GitHub.
 *                   Without it the chatbot still works but gives a fixed, non-AI reply.
 *   GEMINI_MODEL    model name, e.g. gemini-3.5-flash-lite (default). Change it here when
 *                   Google retires a model; no code change needed.
 */
@Component
public class GeminiChatModel implements ChatModel {

    private static final Logger log = LoggerFactory.getLogger(GeminiChatModel.class);
    private static final Set<String> SAFETY_REASONS = Set.of("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST");
    private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";

    private final String apiKey;
    private final String model;
    private final RestClient http;

    public GeminiChatModel(@Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.model:gemini-3.5-flash-lite}") String model) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? "gemini-3.5-flash-lite" : model.trim();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().requestFactory(factory).build();
        if (this.apiKey.isEmpty()) {
            log.warn("GEMINI_API_KEY is not set: the chatbot will give a fixed reply instead of using AI.");
        }
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public String reply(String systemPrompt, List<Turn> history) {
        List<Map<String, Object>> contents = new ArrayList<>();
        for (Turn t : history) {
            contents.add(Map.of(
                    "role", t.fromUser() ? "user" : "model",
                    "parts", List.of(Map.of("text", t.text()))));
        }
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", contents);

        Map<?, ?> response;
        try {
            response = http.post()
                    .uri(BASE + model + ":generateContent")
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientResponseException e) {
            // Status only (403 = bad key, 404 = retired model, 429 = quota); the body could echo the request
            log.warn("Gemini request failed with HTTP {}", e.getStatusCode().value());
            throw new ChatModelException("The AI service refused the request.", e);
        } catch (RestClientException e) {
            log.warn("Gemini request failed: {}", e.getClass().getSimpleName());
            throw new ChatModelException("The AI service could not be reached.", e);
        }

        if (blockedForSafety(response)) {
            log.info("Gemini blocked a chat message for safety reasons");
            throw new SafetyBlockedException();
        }
        String text = extractText(response);
        if (text.isBlank()) {
            throw new ChatModelException("The AI service gave no answer.", null);
        }
        return text.strip();
    }

    /** True when Gemini refused the request or stopped its answer for safety reasons. */
    public static boolean blockedForSafety(Map<?, ?> response) {
        if (response == null) {
            return false;
        }
        if (response.get("promptFeedback") instanceof Map<?, ?> feedback && feedback.get("blockReason") != null) {
            return true;
        }
        return response.get("candidates") instanceof List<?> candidates && !candidates.isEmpty()
                && candidates.get(0) instanceof Map<?, ?> first
                && first.get("finishReason") instanceof String reason
                && SAFETY_REASONS.contains(reason);
    }

    /** candidates[0].content.parts[*].text, joined. */
    public static String extractText(Map<?, ?> response) {
        if (response == null || !(response.get("candidates") instanceof List<?> candidates) || candidates.isEmpty()) {
            return "";
        }
        if (!(candidates.get(0) instanceof Map<?, ?> first) || !(first.get("content") instanceof Map<?, ?> content)
                || !(content.get("parts") instanceof List<?> parts)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Object p : parts) {
            if (p instanceof Map<?, ?> part && part.get("text") instanceof String s
                    && !Boolean.TRUE.equals(part.get("thought"))) {
                sb.append(s);
            }
        }
        return sb.toString();
    }
}
