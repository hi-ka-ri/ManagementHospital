package ra.demo.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ra.demo.model.dto.request.AiChatRequest;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.service.AiAssistantService;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class AiAssistantController {
    private final AiAssistantService service;

    @Operation(
            summary = "Tra cứu thông tin hệ thống qua trợ lý AI",
            description = "Hỗ trợ tra cứu thông tin trong hệ thống (không chẩn đoán, không kê đơn thuốc). "
                    + "Giới hạn số lượt gọi theo người dùng bằng Redis."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Nhận phản hồi từ trợ lý AI thành công"),
            @ApiResponse(responseCode = "429", description = "Vượt quá giới hạn số lượt gọi trợ lý AI trong giờ")
    })
    @PostMapping("/chat")
    public ResponseEntity<ApiDataResponse<String>> chat(
            @Valid @RequestBody AiChatRequest request,
            Authentication authentication
    ) {
        String reply = service.chat(request.getMessage(), authentication.getName());
        return ResponseEntity.ok(ApiDataResponse.success("Nhận phản hồi từ trợ lý AI thành công", reply, 200));
    }

    @Operation(
            summary = "Tra cứu thông tin qua trợ lý AI dạng Streaming (SSE)",
            description = "Trả phản hồi từng chunk văn bản theo thời gian thực (Server-Sent Events), hỗ trợ hủy giữa chừng."
    )
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(
            @Valid @RequestBody AiChatRequest request,
            Authentication authentication
    ) {
        return service.streamChat(request.getMessage(), authentication.getName());
    }
}
