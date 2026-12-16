package io.github.shreeharinadig.payforge.admin;

import io.github.shreeharinadig.payforge.auth.LoginRequest;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService service;

    public AdminController(AdminService service) {
        this.service = service;
    }

    @SecurityRequirements // no token is needed to log in
    @PostMapping("/auth/login")
    public AdminTokenResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }
}
