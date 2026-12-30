package com.travel.config;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.travel.entity.User;
import com.travel.enums.Role;
import com.travel.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

@Configuration
@Slf4j
public class DataInitializer {

    @Value("${ADMIN_EMAIL:}")
    private String configuredAdminEmail;

    @Value("${ADMIN_PASSWORD:}")
    private String configuredAdminPassword;

    private String resolveEnv(String configured, String envName) {
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        String envVal = System.getenv(envName);
        return (envVal != null && !envVal.isBlank()) ? envVal.trim() : null;
    }

    @Bean
    @Transactional
    CommandLineRunner initDatabase(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {

            String adminEmailRaw = resolveEnv(configuredAdminEmail, "ADMIN_EMAIL");
            String adminPassword = resolveEnv(configuredAdminPassword, "ADMIN_PASSWORD");
            long userCount = userRepository.count();

            if (adminEmailRaw == null || adminPassword == null) {
                if (userCount == 0) {
                    throw new IllegalStateException(
                            "ADMIN_EMAIL and ADMIN_PASSWORD environment variables must be set to initialize an empty database"
                    );
                }
                log.info("Database already initialized; skipping admin seed.");
                return;
            }

            String adminEmail = adminEmailRaw.toLowerCase(Locale.ROOT);
            if (!adminEmail.contains("@") || adminPassword.length() < 8) {
                throw new IllegalStateException(
                        "ADMIN_EMAIL must be a valid email and ADMIN_PASSWORD must be at least 8 characters"
                );
            }

            if (userRepository.findByEmailIgnoreCase(adminEmail).isEmpty()) {

                User admin = new User();
                admin.setName("System Admin");
                admin.setEmail(adminEmail);
                admin.setPassword(passwordEncoder.encode(adminPassword));
                admin.setRole(Role.ADMIN);
                admin.setDepartment("Administration");
                admin.setActive(true);

                userRepository.save(admin);

                log.info("Initial admin user created successfully.");
            }
        };
    }
}
