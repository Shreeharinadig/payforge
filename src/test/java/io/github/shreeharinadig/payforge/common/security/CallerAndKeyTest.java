package io.github.shreeharinadig.payforge.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Plain unit tests for who-is-calling and for the token signing key. */
class CallerAndKeyTest {

    private final CurrentCaller caller = new CurrentCaller();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void loginAs(String name, String... roles) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(name, "n/a", roles));
    }

    @Test
    void withNobodyLoggedInTheCallerCheckFailsLoudly() {
        assertThatThrownBy(caller::isAdmin).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aMerchantOwnsOnlyItsOwnDataAndAnAdminOwnsAll() {
        UUID mine = UUID.randomUUID();
        loginAs(mine.toString(), "ROLE_MERCHANT");
        assertThat(caller.canAccess(mine)).isTrue();
        assertThat(caller.canAccess(UUID.randomUUID())).isFalse();
        assertThat(caller.merchantId()).isEqualTo(mine);

        loginAs(UUID.randomUUID().toString(), "ROLE_ADMIN");
        assertThat(caller.canAccess(UUID.randomUUID())).isTrue();
    }

    @Test
    void signingKeyIsRandomWhenUnsetAndRejectedWhenTooShort() {
        SecurityConfig config = new SecurityConfig();
        var empty = new SecurityProperties("", Duration.ofHours(1), false);

        assertThat(config.jwtKey(empty).getEncoded()).hasSize(32);
        assertThat(config.jwtKey(empty).getEncoded()).isNotEqualTo(config.jwtKey(empty).getEncoded());
        assertThatThrownBy(() -> config.jwtKey(new SecurityProperties("too-short", Duration.ofHours(1), false)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> config.jwtKey(new SecurityProperties("", Duration.ofHours(1), true)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PAYFORGE_JWT_SECRET");
        assertThat(config.jwtKey(new SecurityProperties("x".repeat(32), Duration.ofHours(1), false)).getEncoded())
                .hasSize(32);
    }
}
