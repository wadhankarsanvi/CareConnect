package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** OpenAI-compatible chat completions client (Groq default). Never logs keys or full prompts. */
@Service
public class AiClient {
    private static final Logger log = LoggerFactory.getLogger(AiClient.class);
    private static final String UNAVAILABLE = "AI unavailable";

    private final RestClient restClient;
    private final ObjectMapper json;
    private final String apiKey;
    private final String model;
    private final boolean enabled;

    public AiClient(ObjectMapper json,
                    @Value("${app.ai.api-key:}") String apiKey,
                    @Value("${app.ai.model:openai/gpt-oss-120b}") String model,
                    @Value("${app.ai.base-url:https://api.groq.com/openai/v1}") String baseUrl) {
        this.json = json;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.enabled = !this.apiKey.isEmpty();

        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(Duration.ofSeconds(15));
        rf.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl)
                .requestFactory(rf)
                .build();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String chat(String systemPrompt, String userPrompt, boolean jsonMode) {
        if (!enabled) {
            throw ApiException.serviceUnavailable(UNAVAILABLE);
        }
        try {
            return callCompletions(systemPrompt, userPrompt, jsonMode);
        } catch (HttpClientErrorException e) {
            if (jsonMode) {
                log.warn("AI provider rejected json_object format (HTTP {}), retrying without response_format", e.getStatusCode().value());
                try {
                    return callCompletions(systemPrompt, userPrompt, false);
                } catch (Exception retryEx) {
                    log.warn("AI provider retry failed: {}", retryEx.getMessage());
                    throw ApiException.serviceUnavailable(UNAVAILABLE);
                }
            }
            log.warn("AI provider HTTP error: {}", e.getStatusCode().value());
            throw ApiException.serviceUnavailable(UNAVAILABLE);
        } catch (Exception e) {
            log.warn("AI provider call failed: {}", e.getMessage());
            throw ApiException.serviceUnavailable(UNAVAILABLE);
        }
    }

    private String callCompletions(String systemPrompt, String userPrompt, boolean jsonMode) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));
        body.put("temperature", 0.2);
        body.put("max_tokens", 800);
        if (jsonMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }

        String raw = restClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        JsonNode root = json.readTree(raw);
        String content = root.path("choices").path(0).path("message").path("content").asText("");
        if (content.isBlank()) {
            throw ApiException.serviceUnavailable(UNAVAILABLE);
        }
        return jsonMode ? stripCodeFences(content) : content.trim();
    }

    public static String stripCodeFences(String text) {
        if (text == null) return "";
        String s = text.trim();
        if (s.startsWith("```")) {
            int firstNewline = s.indexOf('\n');
            if (firstNewline >= 0) s = s.substring(firstNewline + 1);
            if (s.endsWith("```")) s = s.substring(0, s.length() - 3);
        }
        return s.trim();
    }
}
