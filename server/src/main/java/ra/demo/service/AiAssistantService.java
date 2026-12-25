package ra.demo.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface AiAssistantService {
    String chat(String message, String username);

    SseEmitter streamChat(String message, String username);
}
