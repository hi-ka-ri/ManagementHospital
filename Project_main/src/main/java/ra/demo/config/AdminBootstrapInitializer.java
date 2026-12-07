package ra.demo.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import ra.demo.model.entity.User;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.UserRepository;

@Configuration
@Profile("!dev & !test")
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrapInitializer {

    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin.username:}")
    private String adminUsername;

    @Value("${app.bootstrap.admin.email:}")
    private String adminEmail;

    @Value("${app.bootstrap.admin.password:}")
    private String adminPassword;

    @Bean
    CommandLineRunner bootstrapInitialAdmin(UserRepository userRepository) {
        return args -> {
            if (userRepository.countByRole(RoleName.ADMIN) > 0) {
                return;
            }

            if (isBlank(adminUsername) || isBlank(adminEmail) || isBlank(adminPassword)) {
                log.warn("No ADMIN account exists in database. Set ADMIN_USERNAME, ADMIN_EMAIL, and ADMIN_PASSWORD environment variables to bootstrap the initial administrator.");
                return;
            }

            String username = adminUsername.trim();
            String email = adminEmail.trim();

            if (userRepository.existsByUsername(username) || userRepository.existsByEmail(email)) {
                log.warn("Cannot bootstrap initial ADMIN: username '{}' or email '{}' already exists.", username, email);
                return;
            }

            userRepository.save(User.builder()
                    .username(username)
                    .email(email)
                    .fullName("Quản trị viên hệ thống")
                    .password(passwordEncoder.encode(adminPassword))
                    .role(RoleName.ADMIN)
                    .active(true)
                    .mustChangePassword(false)
                    .build());

            log.info("Bootstrapped initial ADMIN account (username='{}', email='{}').", username, email);
        };
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
