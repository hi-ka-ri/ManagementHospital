package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.mapper.ResponseMapper;
import ra.demo.model.dto.request.ProfileUpdateRequest;
import ra.demo.model.dto.request.UserRequest;
import ra.demo.model.dto.response.AdminResetPasswordResponse;
import ra.demo.model.dto.response.UserResponse;
import ra.demo.model.entity.User;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.RefreshTokenRepository;
import ra.demo.repository.UserRepository;
import ra.demo.service.UserService;

import java.security.SecureRandom;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "!@#$%&*";
    private static final String ALL_CHARS = UPPER + LOWER + DIGITS + SYMBOLS;
    private static final int TEMP_PASSWORD_LENGTH = 12;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository repo;
    private final PasswordEncoder encoder;
    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    public Page<UserResponse> findAll(String keyword, Pageable p) {
        String k = keyword == null ? "" : keyword;

        Page<User> page =
                repo.findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(k, k, p);

        var content = page.getContent()
                .stream()
                .map(ResponseMapper::toUser)
                .collect(Collectors.toList());

        return new PageImpl<>(content, p, page.getTotalElements());
    }

    @Override
    public UserResponse findById(Long id) {
        return ResponseMapper.toUser(getEntity(id));
    }

    private User getEntity(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
    }

    @Override
    @Transactional
    public UserResponse create(UserRequest r) {
        if (repo.existsByUsername(r.getUsername())
                || repo.existsByEmail(r.getEmail())) {
            throw new ConflictException("Username hoặc email đã được sử dụng");
        }

        if (r.getPassword() == null || r.getPassword().isBlank()) {
            throw new ApiException("Mật khẩu không được để trống");
        }

        User saved = repo.save(
                User.builder()
                        .username(r.getUsername())
                        .email(r.getEmail())
                        .fullName(r.getFullName())
                        .phone(r.getPhone())
                        .password(encoder.encode(r.getPassword()))
                        .role(r.getRole())
                        .active(r.getActive() == null || r.getActive())
                        .mustChangePassword(false)
                        .build()
        );

        return ResponseMapper.toUser(saved);
    }

    @Override
    @Transactional
    public UserResponse update(Long id, UserRequest r) {
        User u = getEntity(id);

        if (!u.getEmail().equals(r.getEmail())
                && repo.existsByEmail(r.getEmail())) {
            throw new ConflictException("Email đã được sử dụng");
        }

        u.setEmail(r.getEmail());
        u.setFullName(r.getFullName());
        u.setPhone(r.getPhone());
        u.setRole(r.getRole());
        u.setActive(r.getActive() == null || r.getActive());

        if (r.getPassword() != null && !r.getPassword().isBlank()) {
            u.setPassword(encoder.encode(r.getPassword()));
        }

        return ResponseMapper.toUser(repo.save(u));
    }

    @Override
    @Transactional
    public void deactivate(Long id) {
        User u = getEntity(id);

        if (!u.isActive()) {
            throw new ApiException("Người dùng đã bị vô hiệu hóa");
        }

        u.setActive(false);
        repo.save(u);
    }

    // ===== ADMIN - Mới =====

    @Override
    @Transactional
    public void activate(Long id) {
        User u = getEntity(id);

        if (u.isActive()) {
            throw new ApiException("Người dùng đã đang hoạt động");
        }

        u.setActive(true);
        repo.save(u);
    }

    @Override
    @Transactional
    public AdminResetPasswordResponse resetPasswordByAdmin(Long id) {
        User u = getEntity(id);
        String temporaryPassword = generateTemporaryPassword();
        u.setPassword(encoder.encode(temporaryPassword));
        u.setMustChangePassword(true);
        repo.save(u);
        refreshTokenRepository.deleteByUser(u);
        return AdminResetPasswordResponse.builder()
                .temporaryPassword(temporaryPassword)
                .build();
    }

    @Override
    public Page<UserResponse> findByRole(RoleName role, Pageable pageable) {
        return repo.findByRole(role, pageable)
                .map(ResponseMapper::toUser);
    }

    @Override
    public Page<UserResponse> findInactive(Pageable pageable) {
        return repo.findByActiveFalse(pageable)
                .map(ResponseMapper::toUser);
    }

    // ===== DOCTOR / PATIENT - Profile =====

    @Override
    public UserResponse getProfile(String username) {
        User u = repo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        return ResponseMapper.toUser(u);
    }

    @Override
    @Transactional
    public UserResponse updateProfile(String username, ProfileUpdateRequest request) {
        User u = repo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        u.setFullName(request.getFullName());
        u.setPhone(request.getPhone());

        return ResponseMapper.toUser(repo.save(u));
    }

    private String generateTemporaryPassword() {
        char[] chars = new char[TEMP_PASSWORD_LENGTH];
        chars[0] = UPPER.charAt(SECURE_RANDOM.nextInt(UPPER.length()));
        chars[1] = LOWER.charAt(SECURE_RANDOM.nextInt(LOWER.length()));
        chars[2] = DIGITS.charAt(SECURE_RANDOM.nextInt(DIGITS.length()));
        chars[3] = SYMBOLS.charAt(SECURE_RANDOM.nextInt(SYMBOLS.length()));
        for (int i = 4; i < TEMP_PASSWORD_LENGTH; i++) {
            chars[i] = ALL_CHARS.charAt(SECURE_RANDOM.nextInt(ALL_CHARS.length()));
        }
        // Fisher-Yates shuffle
        for (int i = chars.length - 1; i > 0; i--) {
            int j = SECURE_RANDOM.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return new String(chars);
    }
}
