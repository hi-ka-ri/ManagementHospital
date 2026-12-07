package ra.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ra.demo.model.dto.request.AiChatRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.service.AiAssistantService;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class AiAssistantController {
    private final AiAssistantService service;

    @PostMapping("/chat")
    public ResponseEntity<ApiDataResponse<String>> chat(
            @Valid @RequestBody AiChatRequest request,
            Authentication authentication
    ) {
        String reply = service.chat(request.getMessage(), authentication.getName());
        return ResponseEntity.ok(ApiDataResponse.success("Nhận phản hồi từ trợ lý AI thành công", reply, 200));
    }
}
