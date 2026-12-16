package io.github.shreeharinadig.payforge.admin;

import io.github.shreeharinadig.payforge.auth.BadCredentialsException;
import io.github.shreeharinadig.payforge.auth.LoginRequest;
import io.github.shreeharinadig.payforge.common.security.TokenIssuer;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AdminService {

    static final int MIN_PASSWORD_LENGTH = 12;

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    private final AdminAccountRepository admins;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;
    private final String dummyHash;

    public AdminService(AdminAccountRepository admins, PasswordEncoder passwords, TokenIssuer tokens) {
        this.admins = admins;
        this.passwords = passwords;
        this.tokens = tokens;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    /**
     * Creates the admin if no admin has this email. An existing admin is left alone, so a changed
     * password in the settings does not silently replace the stored one.
     *
     * @return true if an account was created
     */
    public boolean ensureAdmin(String email, String password) {
        if (email.isBlank()) {
            throw new IllegalStateException("The admin email is missing");
        }
        String normalised = email.strip().toLowerCase(Locale.ROOT);
        if (password.length() < MIN_PASSWORD_LENGTH || password.length() > 72) {
            throw new IllegalStateException("The admin password must be " + MIN_PASSWORD_LENGTH
                    + " to 72 characters");
        }
        if (admins.findByEmail(normalised).isPresent()) {
            return false;
        }
        try {
            admins.saveAndFlush(new AdminAccount(normalised, passwords.encode(password)));
        } catch (DataIntegrityViolationException ex) {
            return false; // another instance created it a moment ago
        }
        log.info("Admin account created for {}", normalised);
        return true;
    }

    public AdminTokenResponse login(LoginRequest request) {
        Optional<AdminAccount> admin = admins.findByEmail(request.email().strip().toLowerCase(Locale.ROOT));
        // Always check some hash, so an unknown email takes as long as a wrong password.
        boolean matches = passwords.matches(request.password(),
                admin.map(AdminAccount::passwordHash).orElse(dummyHash));
        if (admin.isEmpty() || !matches) {
            throw new BadCredentialsException();
        }
        TokenIssuer.Issued issued = tokens.issue(admin.get().id(), "ADMIN");
        return new AdminTokenResponse(issued.token(), issued.expiresAt());
    }
}
