package ra.demo.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ra.demo.model.dto.request.UserRequest;
import ra.demo.model.dto.response.AdminResetPasswordResponse;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.UserResponse;
import ra.demo.model.enums.RoleName;
import ra.demo.service.UserService;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class AdminUserController {
    private final UserService service;

    @GetMapping
    public ResponseEntity<ApiDataResponse<Page<UserResponse>>> list(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "id") String sort) {
        return ResponseEntity.ok(ApiDataResponse.success("Get users successfully",
                service.findAll(keyword, PageRequest.of(page, size, Sort.by(sort).descending())), 200));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiDataResponse<UserResponse>> detail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiDataResponse.success("Get user successfully", service.findById(id), 200));
    }

    @PostMapping
    public ResponseEntity<ApiDataResponse<UserResponse>> create(@Valid @RequestBody UserRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiDataResponse.success("Create user successfully", service.create(r), 201));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiDataResponse<UserResponse>> update(
            @PathVariable Long id, @Valid @RequestBody UserRequest r) {
        return ResponseEntity.ok(ApiDataResponse.success("Update user successfully", service.update(id, r), 200));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        service.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    // ===== Mới =====

    /** Kích hoạt lại tài khoản đã bị khóa */
    @PutMapping("/{id}/activate")
    public ResponseEntity<ApiDataResponse<Void>> activate(@PathVariable Long id) {
        service.activate(id);
        return ResponseEntity.ok(ApiDataResponse.success("Kích hoạt tài khoản thành công", null, 200));
    }

    /** Admin đặt lại mật khẩu tạm thời ngẫu nhiên 12 ký tự (trả về 1 lần, bắt đổi ở lần đăng nhập kế tiếp) */
    @Operation(
            summary = "Đặt lại mật khẩu tạm thời cho người dùng",
            description = "Sinh mật khẩu ngẫu nhiên 12 ký tự và trả về duy nhất một lần trong data.temporaryPassword. "
                    + "Tài khoản sẽ bị buộc đổi mật khẩu ở lần đăng nhập tiếp theo."
    )
    @ApiResponse(responseCode = "200", description = "Đặt lại mật khẩu thành công, trả về temporaryPassword một lần")
    @PutMapping("/{id}/reset-password")
    public ResponseEntity<ApiDataResponse<AdminResetPasswordResponse>> resetPassword(@PathVariable Long id) {
        AdminResetPasswordResponse result = service.resetPasswordByAdmin(id);
        return ResponseEntity.ok(ApiDataResponse.success(
                "Đặt lại mật khẩu thành công. Mật khẩu tạm chỉ hiển thị một lần và người dùng sẽ phải đổi mật khẩu ở lần đăng nhập tiếp theo.",
                result,
                200));
    }

    /** Lọc user theo role: ADMIN / DOCTOR / PATIENT */
    @GetMapping("/role/{role}")
    public ResponseEntity<ApiDataResponse<Page<UserResponse>>> byRole(
            @PathVariable RoleName role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get users by role successfully",
                service.findByRole(role, PageRequest.of(page, size, Sort.by("id").descending())), 200));
    }

    /** Danh sách tài khoản đang bị khóa */
    @GetMapping("/inactive")
    public ResponseEntity<ApiDataResponse<Page<UserResponse>>> inactive(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiDataResponse.success("Get inactive users successfully",
                service.findInactive(PageRequest.of(page, size, Sort.by("id").descending())), 200));
    }
}
