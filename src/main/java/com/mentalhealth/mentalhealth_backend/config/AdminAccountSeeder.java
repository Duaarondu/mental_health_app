package com.mentalhealth.mentalhealth_backend.config;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.model.Role;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.service.AuthService;

/**
 * Creates the real admin account from ADMIN_USERNAME and ADMIN_PASSWORD (kept in Secret Manager).
 * Nobody can sign up as an admin, so this is the only way an admin account appears on the live site.
 * Only creates the account if it doesn't exist yet; it never changes an existing account.
 * If the username or password isn't allowed, it logs an error and skips (the site still starts).
 */
@Component
public class AdminAccountSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountSeeder.class);
    static final int MIN_PASSWORD_LENGTH = 12;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public AdminAccountSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder,
            @Value("${app.admin.username:}") String username,
            @Value("${app.admin.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username == null ? "" : username.trim();
        this.password = password == null ? "" : password;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (username.isEmpty() && password.isEmpty()) {
            return;
        }
        // A bad setting only skips creating the admin; the rest of the site keeps working
        if (!AuthService.isValidUsername(username) || username.toLowerCase().startsWith("anon-")) {
            log.error("Admin account NOT created: ADMIN_USERNAME must be 3 to 50 letters, numbers, dots, dashes"
                    + " or underscores (no spaces or @). Fix the admin-username secret and restart.");
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            log.error("Admin account NOT created: ADMIN_PASSWORD must be {} to 72 characters."
                    + " Fix the admin-password secret and restart.", MIN_PASSWORD_LENGTH);
            return;
        }
        if (userRepository.existsByUsername(username)) {
            return;
        }
        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setFirstName("MindCare");
        u.setLastName("Admin");
        u.setRole(Role.ADMIN);
        u.setIsVerified(true);
        u.setIsActive(true);
        userRepository.save(u);
        log.info("Admin account {} created.", username);
    }
}
