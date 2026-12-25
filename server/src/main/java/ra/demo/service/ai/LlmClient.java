package ra.demo.service.ai;

import java.util.function.Consumer;

public interface LlmClient {
    boolean isConfigured();

    String generateReply(String systemInstruction, String userPrompt);

    /**
     * Streams reply chunks progressively to {@code onChunk}.
     * Default implementation delegates to {@link #generateReply} and emits chunks smoothly.
     */
    default void streamReply(String systemInstruction, String userPrompt, Consumer<String> onChunk) {
        String full = generateReply(systemInstruction, userPrompt);
        if (full != null && !full.isEmpty()) {
            onChunk.accept(full);
        }
    }
}
