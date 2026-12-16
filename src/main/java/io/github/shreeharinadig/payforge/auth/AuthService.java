package io.github.shreeharinadig.payforge.auth;

import io.github.shreeharinadig.payforge.common.security.TokenIssuer;
import io.github.shreeharinadig.payforge.merchant.Merchant;
import io.github.shreeharinadig.payforge.merchant.MerchantRepository;
import io.github.shreeharinadig.payforge.merchant.MerchantService;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registration and login. */
@Service
public class AuthService {

    private final MerchantService merchants;
    private final MerchantRepository merchantRepository;
    private final MerchantCredentialRepository credentials;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;
    private final String dummyHash;

    public AuthService(MerchantService merchants, MerchantRepository merchantRepository,
                       MerchantCredentialRepository credentials, PasswordEncoder passwords,
                       TokenIssuer tokens) {
        this.merchants = merchants;
        this.merchantRepository = merchantRepository;
        this.credentials = credentials;
        this.passwords = passwords;
        this.tokens = tokens;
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
        TokenIssuer.Issued issued = tokens.issue(merchant.get().id(), "MERCHANT");
        return new TokenResponse(issued.token(), issued.expiresAt(), merchant.get().id());
    }
}
