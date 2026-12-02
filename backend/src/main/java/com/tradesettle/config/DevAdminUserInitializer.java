package com.tradesettle.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.tradesettle.entity.Role;
import com.tradesettle.entity.User;
import com.tradesettle.repository.UserRepository;

// @Profile("dev") means this never runs (and AdminUserProperties' dev-only
// values never need to exist) outside local development - there is no path to
// an ADMIN account with a known password appearing in a real deployment.
@Component
@Profile("dev")
public class DevAdminUserInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevAdminUserInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminUserProperties adminUserProperties;

    public DevAdminUserInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder,
                                    AdminUserProperties adminUserProperties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminUserProperties = adminUserProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.findByEmail(adminUserProperties.email()).isPresent()) {
            return;
        }

        User admin = new User();
        admin.setName("Admin");
        admin.setEmail(adminUserProperties.email());
        admin.setPasswordHash(passwordEncoder.encode(adminUserProperties.password()));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);

        log.info("Created dev ADMIN user '{}'", adminUserProperties.email());
    }
}
