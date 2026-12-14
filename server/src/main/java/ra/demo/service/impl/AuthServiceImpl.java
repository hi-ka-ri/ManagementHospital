package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.request.*;
import ra.demo.model.dto.response.ForgotPasswordResponse;
import ra.demo.model.dto.response.JwtResponse;
import ra.demo.model.entity.PasswordResetToken;
import ra.demo.model.entity.RefreshToken;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.PasswordResetTokenRepository;
import ra.demo.repository.RefreshTokenRepository;
import ra.demo.repository.UserRepository;
import ra.demo.security.jwt.JwtProvider;
import ra.demo.security.principal.CustomUserDetails;
import ra.demo.service.AuthService;
import ra.demo.service.EmailService;
import ra.demo.service.token.TokenBlacklistService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {
    private static final String FORGOT_PASSWORD_GENERIC_MESSAGE =
            "Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi. Vui lòng kiểm tra hộp thư của bạn.";
    private static final String UNPAID_ACCOUNT_LOGIN_MESSAGE =
            "Tài khoản bệnh nhân chưa được kích hoạt. Vui lòng hoàn tất thanh toán hóa đơn (QR Online hoặc Tiền mặt tại quầy) để được cấp tài khoản.";
    private static final List<AppointmentStatus> UNPAID_GUEST_STATUSES =
            List.of(AppointmentStatus.PENDING_PAYMENT, AppointmentStatus.PENDING_COUNTER);

    private final AuthenticationManager authenticationManager;
    private final JwtProvider jwtProvider;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenBlacklistService tokenBlacklistService;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final Environment environment;
    private final AppointmentRepository appointmentRepository;

    @Override
    public JwtResponse login(LoginRequest r) {
        String normalizedUsername = r.getUsername() != null ? r.getUsername().trim() : "";
        Optional<User> existingUser = userRepository.findByUsername(normalizedUsername);
        if (existingUser.isEmpty()
                && appointmentRepository != null
                && appointmentRepository.existsByGuestPhoneAndStatusIn(normalizedUsername, UNPAID_GUEST_STATUSES)) {
            throw new ForbiddenException(UNPAID_ACCOUNT_LOGIN_MESSAGE);
        }

        Authentication a = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedUsername, r.getPassword()));
        User u = existingUser
                .or(() -> userRepository.findByUsername(normalizedUsername))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        if (!u.isActive()) {
            throw new ForbiddenException("Tài khoản đang bị vô hiệu hóa");
        }
        String access = jwtProvider.generateAccessToken(a);
        String refresh = jwtProvider.generateRefreshToken(normalizedUsername);
        refreshTokenRepository.save(
                RefreshToken.builder()
                        .token(refresh)
                        .user(u)
                        .expiryDate(jwtProvider.expirationAsLocal(refresh))
                        .build());
        return JwtResponse.builder()
                .accessToken(access)
                .refreshToken(refresh)
                .tokenType("Bearer")
                .mustChangePassword(u.isMustChangePassword())
                .build();
    }

    @Override
    @Transactional
    public JwtResponse registerPatient(RegisterRequest r) {
        throw new ForbiddenException(
                "Hệ thống không hỗ trợ tự đăng ký tài khoản. Vui lòng đặt lịch khám và hoàn tất thanh toán để được cấp tài khoản bệnh nhân."
        );
    }

    @Override
    public JwtResponse refresh(RefreshTokenRequest r) {
        String rawRefreshToken = r.getRefreshToken();
        if (!jwtProvider.validate(rawRefreshToken) || !jwtProvider.isRefreshToken(rawRefreshToken)) {
            throw new ApiException("Refresh token không hợp lệ");
        }

        RefreshToken rt = refreshTokenRepository.findByToken(rawRefreshToken)
                .orElseThrow(() -> new ApiException("Refresh token không hợp lệ"));
        if (rt.getExpiryDate().isBefore(LocalDateTime.now())) {
            throw new ApiException("Refresh token đã hết hạn");
        }
        if (!rt.getUser().isActive()) {
            throw new ForbiddenException("Tài khoản đang bị vô hiệu hóa");
        }
        CustomUserDetails details = new CustomUserDetails(rt.getUser());
        String access = jwtProvider.generateAccessToken(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
        return JwtResponse.builder()
                .accessToken(access)
                .refreshToken(rt.getToken())
                .tokenType("Bearer")
                .mustChangePassword(rt.getUser().isMustChangePassword())
                .build();
    }

    @Override
    @Transactional
    public void logout(String h, String refreshToken) {
        if (h == null || !h.startsWith("Bearer ")) {
            throw new ApiException("Thiếu token");
        }
        String token = h.substring(7);
        if (!jwtProvider.validate(token) || !jwtProvider.isAccessToken(token)) {
            throw new ApiException("Access token không hợp lệ");
        }
        tokenBlacklistService.blacklist(token, jwtProvider.expirationAsLocal(token));
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.deleteByToken(refreshToken);
        }
    }

    @Override
    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new ApiException("Mật khẩu cũ không chính xác");
        }
        if (request.getNewPassword().equals(request.getOldPassword())) {
            throw new ApiException("Mật khẩu mới không được trùng với mật khẩu hiện tại");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        refreshTokenRepository.deleteByUser(user);
    }

    @Override
    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        Optional<User> optUser = userRepository.findByEmail(request.getEmail().trim());
        if (optUser.isPresent()) {
            User user = optUser.get();
            List<PasswordResetToken> previousTokens = passwordResetTokenRepository.findByUserAndUsedFalse(user);
            if (!previousTokens.isEmpty()) {
                previousTokens.forEach(t -> t.setUsed(true));
                passwordResetTokenRepository.saveAll(previousTokens);
            }

            String token = UUID.randomUUID().toString();
            passwordResetTokenRepository.save(
                    PasswordResetToken.builder()
                            .token(token)
                            .user(user)
                            .expiryDate(LocalDateTime.now().plusMinutes(30))
                            .used(false)
                            .build());

            if (environment.acceptsProfiles(Profiles.of("dev"))) {
                log.info("[DEV] Password reset token for email={}: {}", user.getEmail(), token);
            }

            try {
                emailService.sendPasswordResetEmail(user.getEmail(), token);
            } catch (Exception ex) {
                log.error("Failed to send password reset email: {}", ex.getMessage());
            }
        }

        return ForgotPasswordResponse.builder()
                .note(FORGOT_PASSWORD_GENERIC_MESSAGE)
                .build();
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        PasswordResetToken token = passwordResetTokenRepository.findByToken(request.getResetToken())
                .orElseThrow(() -> new ApiException("Mã đặt lại mật khẩu không hợp lệ"));
        if (token.isUsed()) {
            throw new ApiException("Mã đặt lại mật khẩu đã được sử dụng");
        }
        if (token.getExpiryDate().isBefore(LocalDateTime.now())) {
            throw new ApiException("Mã đặt lại mật khẩu đã hết hạn");
        }
        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        token.setUsed(true);
        passwordResetTokenRepository.save(token);
        refreshTokenRepository.deleteByUser(user);
    }
}
