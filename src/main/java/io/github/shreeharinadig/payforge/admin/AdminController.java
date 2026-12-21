package io.github.shreeharinadig.payforge.admin;

import io.github.shreeharinadig.payforge.auth.LoginLimiter;
import io.github.shreeharinadig.payforge.auth.LoginRequest;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService service;
    private final LoginLimiter limiter;

    public AdminController(AdminService service, LoginLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    @SecurityRequirements // no token is needed to log in
    @PostMapping("/auth/login")
    public AdminTokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return limiter.guard("admin", http.getRemoteAddr(), request.email(), () -> service.login(request));
    }
}
