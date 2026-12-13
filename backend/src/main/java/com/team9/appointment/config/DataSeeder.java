package com.team9.appointment.config;

import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.UserRepository;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Startup initializer for production-safe maintenance and optional env-configured initial admin bootstrap.
 * Never creates hardcoded demo accounts or demo credentials.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.initial-email:}")
    private String initialAdminEmail;

    @Value("${app.admin.initial-password:}")
    private String initialAdminPassword;

    @Value("${app.admin.initial-name:System Administrator}")
    private String initialAdminName;

    public DataSeeder(
            UserRepository userRepository,
            AppointmentRepository appointmentRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        bootstrapInitialAdminFromEnv();
        backfillMissingQrTokens();
    }

    private void bootstrapInitialAdminFromEnv() {
        if (initialAdminEmail == null || initialAdminEmail.isBlank()
                || initialAdminPassword == null || initialAdminPassword.isBlank()) {
            return;
        }
        String normalizedEmail = initialAdminEmail.trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            return;
        }
        User admin = new User();
        admin.setFullName(
                initialAdminName != null && !initialAdminName.isBlank()
                        ? initialAdminName.trim()
                        : "System Administrator"
        );
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(initialAdminPassword));
        admin.setRole(Role.ADMIN);
        admin.setIsActive(true);
        userRepository.save(admin);
        log.info("Bootstrapped initial administrator account from environment configuration: {}", normalizedEmail);
    }

    private void backfillMissingQrTokens() {
        List<Appointment> legacy = appointmentRepository.findByQrTokenIsNull();
        if (legacy.isEmpty()) {
            return;
        }
        for (Appointment a : legacy) {
            byte[] bytes = new byte[18];
            SECURE_RANDOM.nextBytes(bytes);
            a.setQrToken(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
        }
        appointmentRepository.saveAll(legacy);
    }
}
