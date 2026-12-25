package ra.demo.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Component
@Slf4j
public class GeminiLlmClient implements LlmClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final int maxRetries;
    private final long retryBackoffMs;

    public GeminiLlmClient(
            @Qualifier("geminiRestClient") RestClient restClient,
            ObjectMapper objectMapper,
            @Value("${gemini.api.key:}") String apiKey,
            @Value("${gemini.api.model:gemini-3.8-flash}") String model,
            @Value("${gemini.api.max-retries:2}") int maxRetries,
            @Value("${gemini.api.retry-backoff-ms:400}") long retryBackoffMs
    ) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = (model != null && !model.isBlank()) ? model.trim() : "gemini-3.8-flash";
        this.maxRetries = Math.max(0, maxRetries);
        this.retryBackoffMs = Math.max(0L, retryBackoffMs);
        if (!this.apiKey.isBlank()) {
            log.info("GeminiLlmClient initialized with model={}", this.model);
        }
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    @Override
    public String generateReply(String systemInstruction, String userPrompt) {
        if (!isConfigured()) {
            throw new LlmClientException("Gemini API key is not configured");
        }

        Map<String, Object> requestBody = Map.of(
                "system_instruction", Map.of(
                        "parts", List.of(Map.of("text", systemInstruction))
                ),
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", userPrompt))
                        )
                )
        );

        int maxAttempts = maxRetries + 1;
        LlmClientException lastException = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String rawResponse = restClient.post()
                        .uri("/models/{model}:generateContent", model)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);

                return extractText(rawResponse);
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                boolean retryable = status == 429 || status >= 500;
                if (status == 404) {
                    log.error("Gemini model '{}' returned HTTP 404 (model not found or unavailable for this API key). "
                            + "Verify available models with your API key and update GEMINI_MODEL.", model);
                } else if (status == 401 || status == 403) {
                    log.error("Gemini API rejected credentials with HTTP {} for model={}. Check GEMINI_API_KEY permissions.",
                            status, model);
                } else {
                    log.warn("Gemini API returned HTTP {} for model={} (attempt {}/{})",
                            status, model, attempt, maxAttempts);
                }
                lastException = new LlmClientException("Gemini API error HTTP " + status);
                if (!retryable || attempt == maxAttempts) {
                    throw lastException;
                }
            } catch (ResourceAccessException ex) {
                log.warn("Gemini API network/timeout error for model={} (attempt {}/{}): {}",
                        model, attempt, maxAttempts, ex.getClass().getSimpleName());
                lastException = new LlmClientException("Gemini API timeout or network failure", ex);
                if (attempt == maxAttempts) {
                    throw lastException;
                }
            } catch (LlmClientException ex) {
                throw ex;
            } catch (Exception ex) {
                log.warn("Unexpected error while invoking Gemini API for model={}: {}",
                        model, ex.getClass().getSimpleName());
                throw new LlmClientException("Unexpected Gemini API failure", ex);
            }

            sleepBackoff(attempt);
        }

        throw lastException != null ? lastException : new LlmClientException("Gemini API request failed");
    }

    @Override
    public void streamReply(String systemInstruction, String userPrompt, Consumer<String> onChunk) {
        if (!isConfigured()) {
            throw new LlmClientException("Gemini API key is not configured");
        }

        Map<String, Object> requestBody = Map.of(
                "system_instruction", Map.of(
                        "parts", List.of(Map.of("text", systemInstruction))
                ),
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", userPrompt))
                        )
                )
        );

        try {
            restClient.post()
                    .uri("/models/{model}:streamGenerateContent?alt=sse", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.TEXT_EVENT_STREAM)
                    .body(requestBody)
                    .exchange((request, response) -> {
                        int status = response.getStatusCode().value();
                        if (status >= 400) {
                            throw new LlmClientException("Gemini streaming API error HTTP " + status);
                        }
                        boolean emittedAny = false;
                        try (BufferedReader reader = new BufferedReader(
                                new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (!line.startsWith("data:")) continue;
                                String payload = line.substring(5).trim();
                                if (payload.isEmpty() || "[DONE]".equals(payload)) continue;
                                String delta = tryExtractDeltaText(payload);
                                if (delta != null && !delta.isEmpty()) {
                                    onChunk.accept(delta);
                                    emittedAny = true;
                                }
                            }
                        }
                        if (!emittedAny) {
                            throw new LlmClientException("Empty streaming response from Gemini API");
                        }
                        return null;
                    });
        } catch (LlmClientException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Gemini streaming call failed for model={}: {}", model, ex.getClass().getSimpleName());
            throw new LlmClientException("Gemini streaming failure", ex);
        }
    }

    private String tryExtractDeltaText(String jsonPayload) {
        try {
            JsonNode root = objectMapper.readTree(jsonPayload);
            JsonNode candidates = root.path("candidates");
            if (candidates.isArray() && !candidates.isEmpty()) {
                JsonNode parts = candidates.get(0).path("content").path("parts");
                if (parts.isArray() && !parts.isEmpty()) {
                    return parts.get(0).path("text").asText("");
                }
            }
        } catch (Exception ignored) {
            // ignore partial/non-text SSE frames
        }
        return "";
    }

    private String extractText(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new LlmClientException("Empty response from Gemini API");
        }
        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            JsonNode candidates = root.path("candidates");
            if (candidates.isArray() && !candidates.isEmpty()) {
                JsonNode parts = candidates.get(0).path("content").path("parts");
                if (parts.isArray() && !parts.isEmpty()) {
                    String text = parts.get(0).path("text").asText("");
                    if (!text.isBlank()) {
                        return text;
                    }
                }
            }
            throw new LlmClientException("Invalid response structure from Gemini API");
        } catch (LlmClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new LlmClientException("Failed to parse Gemini API response", ex);
        }
    }

    private void sleepBackoff(int attempt) {
        if (retryBackoffMs <= 0) {
            return;
        }
        try {
            Thread.sleep(retryBackoffMs * attempt);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new LlmClientException("Interrupted while retrying Gemini API request", ie);
        }
    }
}
