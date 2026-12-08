package ra.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.model.dto.request.ForgotPasswordRequest;
import ra.demo.model.dto.request.LoginRequest;
import ra.demo.model.dto.request.RefreshTokenRequest;
import ra.demo.model.dto.request.ResetPasswordRequest;
import ra.demo.model.dto.response.ForgotPasswordResponse;
import ra.demo.model.dto.response.JwtResponse;
import ra.demo.model.entity.PasswordResetToken;
import ra.demo.model.entity.RefreshToken;
import ra.demo.model.entity.User;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.PasswordResetTokenRepository;
import ra.demo.repository.RefreshTokenRepository;
import ra.demo.repository.UserRepository;
import ra.demo.security.jwt.JwtProvider;
import ra.demo.security.principal.CustomUserDetails;
import ra.demo.service.impl.AuthServiceImpl;
import ra.demo.service.token.TokenBlacklistService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock AuthenticationManager authenticationManager;
    @Mock JwtProvider jwtProvider;
    @Mock UserRepository userRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;
    @Mock TokenBlacklistService tokenBlacklistService;
    @Mock PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock EmailService emailService;
    @Mock Environment environment;

    @InjectMocks AuthServiceImpl service;

    @Test
    void login_shouldReturnTokensAndMustChangePasswordFlag_whenUserActive() {
        User user = User.builder()
                .id(1L).username("patient1").email("p1@gmail.com")
                .fullName("Patient One").password("encoded")
                .role(RoleName.PATIENT).active(true).mustChangePassword(true).build();
        Authentication auth = new UsernamePasswordAuthenticationToken(new CustomUserDetails(user), null);
        LoginRequest req = new LoginRequest();
        req.setUsername("patient1");
        req.setPassword("TempPass@123");

        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(userRepository.findByUsername("patient1")).thenReturn(Optional.of(user));
        when(jwtProvider.generateAccessToken(auth)).thenReturn("access-jwt");
        when(jwtProvider.generateRefreshToken("patient1")).thenReturn("refresh-jwt");
        when(jwtProvider.expirationAsLocal("refresh-jwt")).thenReturn(LocalDateTime.now().plusDays(7));

        JwtResponse res = service.login(req);

        assertEquals("access-jwt", res.getAccessToken());
        assertEquals("refresh-jwt", res.getRefreshToken());
        assertEquals("Bearer", res.getTokenType());
        assertTrue(res.isMustChangePassword());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void login_shouldThrowForbidden_whenUserInactive() {
        User user = User.builder()
                .id(1L).username("locked").email("locked@gmail.com")
                .fullName("Locked").password("encoded")
                .role(RoleName.PATIENT).active(false).build();
        Authentication auth = new UsernamePasswordAuthenticationToken(new CustomUserDetails(user), null);
        LoginRequest req = new LoginRequest();
        req.setUsername("locked");
        req.setPassword("secret");

        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(userRepository.findByUsername("locked")).thenReturn(Optional.of(user));

        assertThrows(ForbiddenException.class, () -> service.login(req));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void refresh_shouldIssueNewAccessToken_whenRefreshTokenValid() {
        User user = User.builder()
                .id(2L).username("doctor1").email("d1@hospital.com")
                .fullName("Doctor One").password("encoded")
                .role(RoleName.DOCTOR).active(true).mustChangePassword(false).build();
        RefreshToken stored = RefreshToken.builder()
                .id(10L).token("valid-refresh").user(user)
                .expiryDate(LocalDateTime.now().plusDays(3)).build();
        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("valid-refresh");

        when(jwtProvider.validate("valid-refresh")).thenReturn(true);
        when(jwtProvider.isRefreshToken("valid-refresh")).thenReturn(true);
        when(refreshTokenRepository.findByToken("valid-refresh")).thenReturn(Optional.of(stored));
        when(jwtProvider.generateAccessToken(any())).thenReturn("new-access-jwt");

        JwtResponse res = service.refresh(req);

        assertEquals("new-access-jwt", res.getAccessToken());
        assertEquals("valid-refresh", res.getRefreshToken());
    }

    @Test
    void refresh_shouldRejectAccessToken() {
        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("this-is-an-access-token");

        when(jwtProvider.validate("this-is-an-access-token")).thenReturn(true);
        when(jwtProvider.isRefreshToken("this-is-an-access-token")).thenReturn(false);

        assertThrows(ApiException.class, () -> service.refresh(req));
        verify(refreshTokenRepository, never()).findByToken(any());
    }

    @Test
    void logout_shouldBlacklistAccessTokenAndDeleteRefreshToken() {
        LocalDateTime exp = LocalDateTime.now().plusMinutes(10);
        when(jwtProvider.validate("access-jwt")).thenReturn(true);
        when(jwtProvider.isAccessToken("access-jwt")).thenReturn(true);
        when(jwtProvider.expirationAsLocal("access-jwt")).thenReturn(exp);

        service.logout("Bearer access-jwt", "refresh-jwt");

        verify(tokenBlacklistService).blacklist("access-jwt", exp);
        verify(refreshTokenRepository).deleteByToken("refresh-jwt");
    }

    @Test
    void forgotPassword_shouldSendEmailAndReturnGenericResponse_whenEmailExists() {
        User user = User.builder()
                .id(3L).username("patient1").email("patient1@gmail.com")
                .fullName("Patient").password("encoded").role(RoleName.PATIENT).active(true).build();
        ForgotPasswordRequest req = new ForgotPasswordRequest();
        req.setEmail("patient1@gmail.com");

        when(userRepository.findByEmail("patient1@gmail.com")).thenReturn(Optional.of(user));
        when(passwordResetTokenRepository.findByUserAndUsedFalse(user)).thenReturn(List.of());
        when(environment.acceptsProfiles(any(Profiles.class))).thenReturn(false);

        ForgotPasswordResponse res = service.forgotPassword(req);

        assertNotNull(res.getNote());
        assertTrue(res.getNote().contains("Nếu email tồn tại"));

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(tokenCaptor.capture());
        PasswordResetToken saved = tokenCaptor.getValue();
        assertFalse(saved.isUsed());
        assertTrue(saved.getExpiryDate().isAfter(LocalDateTime.now().plusMinutes(25)));
        verify(emailService).sendPasswordResetEmail(eq("patient1@gmail.com"), eq(saved.getToken()));
    }

    @Test
    void forgotPassword_shouldReturnSameGenericResponse_whenEmailDoesNotExist() {
        ForgotPasswordRequest req = new ForgotPasswordRequest();
        req.setEmail("nobody@gmail.com");

        when(userRepository.findByEmail("nobody@gmail.com")).thenReturn(Optional.empty());

        ForgotPasswordResponse res = service.forgotPassword(req);

        assertNotNull(res.getNote());
        assertTrue(res.getNote().contains("Nếu email tồn tại"));
        verifyNoInteractions(emailService);
        verify(passwordResetTokenRepository, never()).save(any());
    }

    @Test
    void resetPassword_shouldUpdatePasswordAndMarkTokenUsed_whenValid() {
        User user = User.builder()
                .id(4L).username("patient1").email("p1@gmail.com")
                .fullName("Patient").password("old-encoded")
                .role(RoleName.PATIENT).active(true).mustChangePassword(true).build();
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .id(1L).token("valid-reset-token").user(user)
                .expiryDate(LocalDateTime.now().plusMinutes(20)).used(false).build();
        ResetPasswordRequest req = new ResetPasswordRequest("valid-reset-token", "newPassword123");

        when(passwordResetTokenRepository.findByToken("valid-reset-token")).thenReturn(Optional.of(resetToken));
        when(passwordEncoder.encode("newPassword123")).thenReturn("new-encoded");

        service.resetPassword(req);

        assertEquals("new-encoded", user.getPassword());
        assertFalse(user.isMustChangePassword());
        assertTrue(resetToken.isUsed());
        verify(userRepository).save(user);
        verify(passwordResetTokenRepository).save(resetToken);
        verify(refreshTokenRepository).deleteByUser(user);
    }

    @Test
    void resetPassword_shouldThrow_whenTokenExpired() {
        User user = User.builder().id(4L).username("patient1").build();
        PasswordResetToken expiredToken = PasswordResetToken.builder()
                .id(1L).token("expired-token").user(user)
                .expiryDate(LocalDateTime.now().minusMinutes(1)).used(false).build();
        ResetPasswordRequest req = new ResetPasswordRequest("expired-token", "newPassword123");

        when(passwordResetTokenRepository.findByToken("expired-token")).thenReturn(Optional.of(expiredToken));

        assertThrows(ApiException.class, () -> service.resetPassword(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void resetPassword_shouldThrow_whenTokenAlreadyUsed() {
        User user = User.builder().id(4L).username("patient1").build();
        PasswordResetToken usedToken = PasswordResetToken.builder()
                .id(1L).token("used-token").user(user)
                .expiryDate(LocalDateTime.now().plusMinutes(20)).used(true).build();
        ResetPasswordRequest req = new ResetPasswordRequest("used-token", "newPassword123");

        when(passwordResetTokenRepository.findByToken("used-token")).thenReturn(Optional.of(usedToken));

        assertThrows(ApiException.class, () -> service.resetPassword(req));
        verify(userRepository, never()).save(any());
    }
}
