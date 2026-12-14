package ra.demo.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.model.dto.request.*;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.ForgotPasswordResponse;
import ra.demo.model.dto.response.JwtResponse;
import ra.demo.service.AuthService;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    public static final String REFRESH_COOKIE_NAME = "hms_refresh_token";

    private final AuthService authService;

    @Value("${app.cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs = 604800000L;

    @PostMapping("/login")
    public ResponseEntity<ApiDataResponse<JwtResponse>> login(
            @Valid @RequestBody LoginRequest r,
            HttpServletResponse response
    ) {
        JwtResponse jwt = authService.login(r);
        attachRefreshCookie(response, jwt.getRefreshToken());
        return ResponseEntity.ok(ApiDataResponse.success("Login successfully", jwt, 200));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiDataResponse<JwtResponse>> register(@RequestBody(required = false) RegisterRequest r) {
        throw new ForbiddenException(
                "Hệ thống không hỗ trợ tự đăng ký tài khoản. Vui lòng đặt lịch khám và hoàn tất thanh toán để được cấp tài khoản bệnh nhân."
        );
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiDataResponse<JwtResponse>> refresh(
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestBody(required = false) RefreshTokenRequest body
    ) {
        String token = extractRefreshToken(request, body);
        if (token == null || token.isBlank()) {
            throw new ApiException("Thiếu refresh token");
        }
        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken(token);
        JwtResponse jwt = authService.refresh(req);
        attachRefreshCookie(response, jwt.getRefreshToken());
        return ResponseEntity.ok(ApiDataResponse.success("Refresh token successfully", jwt, 200));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiDataResponse<Void>> logout(
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestBody(required = false) RefreshTokenRequest refresh
    ) {
        String refreshToken = extractRefreshToken(request, refresh);
        authService.logout(request.getHeader("Authorization"), refreshToken);
        clearRefreshCookie(response);
        return ResponseEntity.ok(ApiDataResponse.success("Logout successfully", null, 200));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiDataResponse<Void>> changePassword(Authentication a,
                                                                @Valid @RequestBody ChangePasswordRequest r) {
        authService.changePassword(a.getName(), r);
        return ResponseEntity.ok(ApiDataResponse.success("Change password successfully", null, 200));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiDataResponse<ForgotPasswordResponse>> forgot(@Valid @RequestBody ForgotPasswordRequest r) {
        ForgotPasswordResponse response = authService.forgotPassword(r);
        return ResponseEntity.ok(ApiDataResponse.success(response.getNote(), response, 200));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiDataResponse<Void>> reset(@Valid @RequestBody ResetPasswordRequest r) {
        authService.resetPassword(r);
        return ResponseEntity.ok(ApiDataResponse.success("Reset password successfully", null, 200));
    }

    private String extractRefreshToken(HttpServletRequest request, RefreshTokenRequest body) {
        if (request != null && request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (REFRESH_COOKIE_NAME.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                    return cookie.getValue();
                }
            }
        }
        return body != null ? body.getRefreshToken() : null;
    }

    private void attachRefreshCookie(HttpServletResponse response, String refreshToken) {
        if (response == null || refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, refreshToken)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(Duration.ofMillis(Math.max(refreshExpirationMs, 60_000L)))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        if (response == null) {
            return;
        }
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(Duration.ZERO)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
