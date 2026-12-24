package ra.demo.security.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;
import ra.demo.security.jwt.JwtAuthFilter;

@Configuration
@RequiredArgsConstructor
public class SpringSecurityConfig {
    private final JwtAuthFilter jwtAuthFilter;
    private final CorsConfigurationSource corsConfigurationSource;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration c) throws Exception {
        return c.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Cho phép tất cả CORS preflight OPTIONS requests
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Actuator health check (Docker / CI-CD)
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        // Cổng thông tin phòng khám, Chatbot AI chọn khoa, Đặt lịch & Thanh toán QR công khai
                        .requestMatchers("/api/v1/public/**").permitAll()
                        // Auth endpoints (KHÔNG cho phép tự đăng ký công khai /register)
                        .requestMatchers("/api/v1/auth/login", "/api/v1/auth/refresh",
                                "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password").permitAll()
                        // Swagger / OpenAPI — không yêu cầu xác thực
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/v3/api-docs").permitAll()
                        .requestMatchers("/api/v1/auth/logout", "/api/v1/auth/change-password").authenticated()
                        // Public: xem review và hồ sơ bác sĩ (không cần đăng nhập)
                        .requestMatchers(HttpMethod.GET, "/api/v1/reviews/**", "/api/v1/doctors/**").permitAll()
                        // Quầy lễ tân & thu ngân
                        .requestMatchers("/api/v1/staff/counter/**").hasAnyRole("RECEPTIONIST", "ADMIN")
                        // Kho thuốc theo lô / FEFO / Nhà cung cấp (Admin & Dược sĩ)
                        .requestMatchers("/api/v1/staff/inventory/**").hasAnyRole("ADMIN", "PHARMACIST")
                        .requestMatchers("/api/v1/admin/medicines/**").hasAnyRole("ADMIN", "PHARMACIST")
                        .requestMatchers("/api/v1/staff/**").hasAnyRole("ADMIN", "DOCTOR", "RECEPTIONIST", "PHARMACIST")
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/doctor/**").hasRole("DOCTOR")
                        .requestMatchers("/api/v1/patient/**").hasRole("PATIENT")
                        .requestMatchers("/api/v1/audit-logs/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class).build();
    }
}
