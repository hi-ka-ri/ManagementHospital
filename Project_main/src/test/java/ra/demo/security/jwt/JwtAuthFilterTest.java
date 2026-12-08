package ra.demo.security.jwt;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import ra.demo.model.entity.User;
import ra.demo.model.enums.RoleName;
import ra.demo.security.principal.CustomUserDetails;
import ra.demo.security.principal.CustomUserDetailsService;
import ra.demo.service.token.TokenBlacklistService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

    @Mock JwtProvider jwtProvider;
    @Mock CustomUserDetailsService userDetailsService;
    @Mock TokenBlacklistService tokenBlacklistService;
    @Mock FilterChain filterChain;

    private JwtAuthFilter filter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        filter = new JwtAuthFilter(jwtProvider, userDetailsService, tokenBlacklistService, mapper);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void doFilterInternal_shouldAuthenticate_whenValidAccessToken() throws Exception {
        User user = User.builder()
                .id(1L).username("patient1").email("p1@gmail.com")
                .fullName("Patient").password("encoded")
                .role(RoleName.PATIENT).active(true).mustChangePassword(false).build();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/patient/appointments");
        req.addHeader("Authorization", "Bearer valid-access-token");
        MockHttpServletResponse res = new MockHttpServletResponse();

        when(jwtProvider.validate("valid-access-token")).thenReturn(true);
        when(jwtProvider.isAccessToken("valid-access-token")).thenReturn(true);
        when(tokenBlacklistService.isBlacklisted("valid-access-token")).thenReturn(false);
        when(jwtProvider.getUsername("valid-access-token")).thenReturn("patient1");
        when(userDetailsService.loadUserByUsername("patient1")).thenReturn(new CustomUserDetails(user));

        filter.doFilter(req, res, filterChain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("patient1", SecurityContextHolder.getContext().getAuthentication().getName());
        verify(filterChain).doFilter(req, res);
    }

    @Test
    void doFilterInternal_shouldRejectRefreshToken() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/patient/appointments");
        req.addHeader("Authorization", "Bearer refresh-token-value");
        MockHttpServletResponse res = new MockHttpServletResponse();

        when(jwtProvider.validate("refresh-token-value")).thenReturn(true);
        when(jwtProvider.isAccessToken("refresh-token-value")).thenReturn(false);

        filter.doFilter(req, res, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(userDetailsService);
        verify(filterChain).doFilter(req, res);
    }

    @Test
    void doFilterInternal_shouldRejectBlacklistedToken() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/patient/appointments");
        req.addHeader("Authorization", "Bearer revoked-access-token");
        MockHttpServletResponse res = new MockHttpServletResponse();

        when(jwtProvider.validate("revoked-access-token")).thenReturn(true);
        when(jwtProvider.isAccessToken("revoked-access-token")).thenReturn(true);
        when(tokenBlacklistService.isBlacklisted("revoked-access-token")).thenReturn(true);

        filter.doFilter(req, res, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(userDetailsService);
        verify(filterChain).doFilter(req, res);
    }

    @Test
    void doFilterInternal_shouldBlockProtectedEndpointsWith403_whenMustChangePassword() throws Exception {
        User user = User.builder()
                .id(1L).username("patient1").email("p1@gmail.com")
                .fullName("Patient").password("encoded")
                .role(RoleName.PATIENT).active(true).mustChangePassword(true).build();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/patient/appointments");
        req.addHeader("Authorization", "Bearer temp-access-token");
        MockHttpServletResponse res = new MockHttpServletResponse();

        when(jwtProvider.validate("temp-access-token")).thenReturn(true);
        when(jwtProvider.isAccessToken("temp-access-token")).thenReturn(true);
        when(tokenBlacklistService.isBlacklisted("temp-access-token")).thenReturn(false);
        when(jwtProvider.getUsername("temp-access-token")).thenReturn("patient1");
        when(userDetailsService.loadUserByUsername("patient1")).thenReturn(new CustomUserDetails(user));

        filter.doFilter(req, res, filterChain);

        assertEquals(403, res.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain, never()).doFilter(req, res);
    }

    @Test
    void doFilterInternal_shouldAllowChangePasswordEndpoint_whenMustChangePassword() throws Exception {
        User user = User.builder()
                .id(1L).username("patient1").email("p1@gmail.com")
                .fullName("Patient").password("encoded")
                .role(RoleName.PATIENT).active(true).mustChangePassword(true).build();
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/change-password");
        req.addHeader("Authorization", "Bearer temp-access-token");
        MockHttpServletResponse res = new MockHttpServletResponse();

        when(jwtProvider.validate("temp-access-token")).thenReturn(true);
        when(jwtProvider.isAccessToken("temp-access-token")).thenReturn(true);
        when(tokenBlacklistService.isBlacklisted("temp-access-token")).thenReturn(false);
        when(jwtProvider.getUsername("temp-access-token")).thenReturn("patient1");
        when(userDetailsService.loadUserByUsername("patient1")).thenReturn(new CustomUserDetails(user));

        filter.doFilter(req, res, filterChain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(req, res);
    }
}
