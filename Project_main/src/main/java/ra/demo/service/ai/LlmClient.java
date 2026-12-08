package ra.demo.service.ai;

public interface LlmClient {
    boolean isConfigured();

    String generateReply(String systemInstruction, String userPrompt);
}
