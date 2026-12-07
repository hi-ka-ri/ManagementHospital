package ra.demo.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import ra.demo.model.dto.request.ProfileUpdateRequest;
import ra.demo.model.dto.request.UserRequest;
import ra.demo.model.dto.response.AdminResetPasswordResponse;
import ra.demo.model.dto.response.UserResponse;
import ra.demo.model.enums.RoleName;

public interface UserService {
    Page<UserResponse> findAll(String keyword, Pageable pageable);

    UserResponse findById(Long id);

    UserResponse create(UserRequest request);

    UserResponse update(Long id, UserRequest request);

    void deactivate(Long id);

    // ===== ADMIN - Mới =====
    void activate(Long id);

    AdminResetPasswordResponse resetPasswordByAdmin(Long id);

    Page<UserResponse> findByRole(RoleName role, Pageable pageable);

    Page<UserResponse> findInactive(Pageable pageable);

    // ===== DOCTOR / PATIENT - Profile =====
    UserResponse getProfile(String username);

    UserResponse updateProfile(String username, ProfileUpdateRequest request);
}
