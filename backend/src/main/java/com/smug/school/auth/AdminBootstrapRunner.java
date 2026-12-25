package com.smug.school.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private final AdminBootstrapService bootstrapService;

    public AdminBootstrapRunner(AdminBootstrapService bootstrapService) {
        this.bootstrapService = bootstrapService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (PasswordResetRunner.isResetMode(args)) {
            return;
        }
        bootstrapService.bootstrapIfNeeded();
    }
}
