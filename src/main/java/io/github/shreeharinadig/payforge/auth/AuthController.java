package io.github.shreeharinadig.payforge.auth;

import io.github.shreeharinadig.payforge.merchant.dto.MerchantResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** The two endpoints that need no token. */
@RestController
@SecurityRequirements // tells Swagger UI that no token is needed here
public class AuthController {

    private final AuthService service;
    private final LoginLimiter limiter;

    public AuthController(AuthService service, LoginLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    @PostMapping("/api/v1/merchants")
    public ResponseEntity<MerchantResponse> register(@Valid @RequestBody RegisterRequest request) {
        MerchantResponse created = MerchantResponse.from(service.register(request));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .build(created.id());
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/api/v1/auth/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return limiter.guard("merchant", http.getRemoteAddr(), request.email(), () -> service.login(request));
    }
}
