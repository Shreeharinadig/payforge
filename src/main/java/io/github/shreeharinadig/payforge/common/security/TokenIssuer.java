package io.github.shreeharinadig.payforge.common.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Signs access tokens. The only place that decides what a token contains. */
@Component
public class TokenIssuer {

    /** @param expiresAt when the token stops being accepted */
    public record Issued(String token, Instant expiresAt) {
    }

    private final JwtEncoder encoder;
    private final SecurityProperties properties;

    public TokenIssuer(JwtEncoder encoder, SecurityProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    /** @param role "MERCHANT" or "ADMIN" */
    public Issued issue(UUID subject, String role) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expires = now.plus(properties.tokenLifetime());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(subject.toString())
                .issuedAt(now)
                .expiresAt(expires)
                .claim(SecurityConfig.ROLE_CLAIM, role)
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new Issued(token, expires);
    }
}
