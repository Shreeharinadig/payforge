package io.github.shreeharinadig.payforge.common.security;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Answers "who is calling, and is this their data?" (rule R8). Services report somebody else's
 * data as "not found", so a caller cannot even learn that it exists.
 */
@Component
public class CurrentCaller {

    public boolean isAdmin() {
        return authentication().getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    /** The logged-in merchant. The token's subject is the merchant id. */
    public UUID merchantId() {
        return UUID.fromString(authentication().getName());
    }

    public boolean canAccess(UUID merchantId) {
        return isAdmin() || merchantId().equals(merchantId);
    }

    private static Authentication authentication() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new IllegalStateException("No caller: this code must run inside a logged-in request");
        }
        return authentication;
    }
}
