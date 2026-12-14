package ra.demo.controller;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import ra.demo.exception.ForbiddenException;
import ra.demo.model.dto.request.LoginRequest;
import ra.demo.model.dto.request.RefreshTokenRequest;
import ra.demo.model.dto.request.RegisterRequest;
import ra.demo.model.dto.response.JwtResponse;
import ra.demo.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthControllerTest {
    private final AuthService service = mock(AuthService.class);
    private final AuthController controller = new AuthController(service);

    @Test
    void login_shouldReturn200TokenAndSetHttpOnlyCookie() {
        LoginRequest r = new LoginRequest(); r.setUsername("admin"); r.setPassword("123456");
        when(service.login(r)).thenReturn(JwtResponse.builder().accessToken("access").refreshToken("refresh").tokenType("Bearer").build());
        MockHttpServletResponse httpRes = new MockHttpServletResponse();

        var response = controller.login(r, httpRes);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("access", response.getBody().getData().getAccessToken());
        String setCookie = httpRes.getHeader("Set-Cookie");
        assertNotNull(setCookie);
        assertTrue(setCookie.contains("hms_refresh_token=refresh"));
        assertTrue(setCookie.contains("HttpOnly"));
    }

    @Test
    void refresh_shouldReturnNewAccessToken() {
        RefreshTokenRequest r = new RefreshTokenRequest(); r.setRefreshToken("refresh");
        when(service.refresh(any(RefreshTokenRequest.class)))
                .thenReturn(JwtResponse.builder().accessToken("new-access").refreshToken("refresh").tokenType("Bearer").build());
        MockHttpServletRequest httpReq = new MockHttpServletRequest();
        MockHttpServletResponse httpRes = new MockHttpServletResponse();

        var response = controller.refresh(httpReq, httpRes, r);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("new-access", response.getBody().getData().getAccessToken());
    }

    @Test
    void register_shouldThrowForbiddenBecauseSelfRegistrationIsDisabled() {
        assertThrows(ForbiddenException.class, () -> controller.register(new RegisterRequest()));
    }
}
