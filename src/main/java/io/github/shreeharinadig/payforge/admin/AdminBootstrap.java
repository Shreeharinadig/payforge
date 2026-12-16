package io.github.shreeharinadig.payforge.admin;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** At startup, creates the first admin if the settings name one. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final AdminProperties properties;
    private final AdminService service;

    public AdminBootstrap(AdminProperties properties, AdminService service) {
        this.properties = properties;
        this.service = service;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.email().isBlank() || !properties.password().isBlank()) {
            // Giving only one of the two is a mistake worth stopping for.
            service.ensureAdmin(properties.email(), properties.password());
        }
    }
}
