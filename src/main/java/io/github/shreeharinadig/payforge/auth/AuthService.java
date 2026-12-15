package io.github.shreeharinadig.payforge.auth;

import io.github.shreeharinadig.payforge.common.security.SecurityConfig;
import io.github.shreeharinadig.payforge.common.security.SecurityProperties;
import io.github.shreeharinadig.payforge.merchant.Merchant;
import io.github.shreeharinadig.payforge.merchant.MerchantRepository;
import io.github.shreeharinadig.payforge.merchant.MerchantService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registration and login. */
@Service
public class AuthService {

    private final MerchantService merchants;
    private final MerchantRepository merchantRepository;
    private final MerchantCredentialRepository credentials;
    private final PasswordEncoder passwords;
    private final JwtEncoder tokens;
    private final SecurityProperties properties;
    private final String dummyHash;

    public AuthService(MerchantService merchants, MerchantRepository merchantRepository,
                       MerchantCredentialRepository credentials, PasswordEncoder passwords,
                       JwtEncoder tokens, SecurityProperties properties) {
        this.merchants = merchants;
        this.merchantRepository = merchantRepository;
        this.credentials = credentials;
        this.passwords = passwords;
        this.tokens = tokens;
        this.properties = properties;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    /** The merchant and the password are saved together or not at all. */
    @Transactional
    public Merchant register(RegisterRequest request) {
        Merchant merchant = merchants.create(request.details());
        credentials.save(new MerchantCredential(merchant.id(), passwords.encode(request.password())));
        return merchant;
    }

    public TokenResponse login(LoginRequest request) {
        Optional<Merchant> merchant = merchantRepository
                .findByEmail(request.email().strip().toLowerCase(Locale.ROOT));
        Optional<MerchantCredential> credential = merchant.flatMap(m -> credentials.findById(m.id()));
        // Always check some hash, so an unknown email takes as long as a wrong password.
        boolean matches = passwords.matches(request.password(),
                credential.map(MerchantCredential::passwordHash).orElse(dummyHash));
        if (credential.isEmpty() || !matches) {
            throw new BadCredentialsException();
        }
        return issue(merchant.get().id());
    }

    private TokenResponse issue(UUID merchantId) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expires = now.plus(properties.tokenLifetime());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(merchantId.toString())
                .issuedAt(now)
                .expiresAt(expires)
                .claim(SecurityConfig.ROLE_CLAIM, "MERCHANT")
                .build();
        String token = tokens.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new TokenResponse(token, expires, merchantId);
    }
}
