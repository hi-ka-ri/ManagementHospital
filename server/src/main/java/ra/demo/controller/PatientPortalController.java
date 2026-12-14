package ra.demo.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.PatientPortalOverviewResponse;
import ra.demo.service.PatientPortalService;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/patient/portal")
@RequiredArgsConstructor
public class PatientPortalController {

    private final PatientPortalService patientPortalService;

    @GetMapping("/overview")
    public ResponseEntity<ApiDataResponse<PatientPortalOverviewResponse>> getOverview(Authentication authentication) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy thông tin Cổng Hồ sơ Bệnh nhân thành công",
                patientPortalService.getOverview(authentication.getName()),
                200
        ));
    }

    @PostMapping("/records/{recordId}/explain-prescription")
    public ResponseEntity<ApiDataResponse<Map<String, String>>> explainPrescription(
            @PathVariable Long recordId,
            Authentication authentication
    ) {
        String explanation = patientPortalService.explainPrescription(recordId, authentication.getName());
        return ResponseEntity.ok(ApiDataResponse.success(
                "Giải thích đơn thuốc thành công",
                Map.of("reply", explanation),
                200
        ));
    }
}
