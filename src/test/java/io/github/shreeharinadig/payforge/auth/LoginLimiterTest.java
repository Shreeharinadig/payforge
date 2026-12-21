package io.github.shreeharinadig.payforge.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Plain unit tests with a clock we can move, so no test waits. */
class LoginLimiterTest {

    /** A clock that only moves when the test says so. */
    private static final class MovableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MovableClock clock = new MovableClock();
    private final LoginLimiter limiter =
            new LoginLimiter(new LoginLimitProperties(3, 5, Duration.ofMinutes(15)), clock);

    private String attempt(String address, String email, boolean passwordIsRight) {
        return limiter.guard("merchant", address, email, () -> {
            if (!passwordIsRight) {
                throw new BadCredentialsException();
            }
            return "token";
        });
    }

    private void fail(String address, String email) {
        assertThatThrownBy(() -> attempt(address, email, false)).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void anAccountIsBlockedAfterTooManyWrongPasswordsEvenForTheRightOne() {
        for (int i = 0; i < 3; i++) {
            fail("1.1.1.1", "a@example.com");
        }

        assertThatThrownBy(() -> attempt("1.1.1.1", "a@example.com", true))
                .isInstanceOfSatisfying(TooManyAttemptsException.class,
                        ex -> assertThat(ex.retryAfterSeconds()).isBetween(1L, 15L * 60 + 1));
    }

    @Test
    void theBlockEndsWhenTheWindowEnds() {
        for (int i = 0; i < 3; i++) {
            fail("1.1.1.1", "a@example.com");
        }

        clock.advance(Duration.ofMinutes(14));
        assertThatThrownBy(() -> attempt("1.1.1.1", "a@example.com", true))
                .isInstanceOf(TooManyAttemptsException.class);

        clock.advance(Duration.ofMinutes(2));
        assertThat(attempt("1.1.1.1", "a@example.com", true)).isEqualTo("token");
    }

    @Test
    void aSuccessfulLoginClearsTheAccountCount() {
        fail("1.1.1.1", "a@example.com");
        fail("1.1.1.1", "a@example.com");
        attempt("1.1.1.1", "a@example.com", true);

        fail("1.1.1.1", "a@example.com");
        fail("1.1.1.1", "a@example.com");
        assertThat(attempt("1.1.1.1", "a@example.com", true)).isEqualTo("token"); // not yet blocked
    }

    @Test
    void anotherAddressOrAnotherEmailIsNotAffectedByOneAccountBlock() {
        for (int i = 0; i < 3; i++) {
            fail("1.1.1.1", "a@example.com");
        }

        assertThat(attempt("2.2.2.2", "a@example.com", true)).isEqualTo("token");
        assertThat(attempt("1.1.1.1", "b@example.com", true)).isEqualTo("token");
    }

    @Test
    void emailsThatDifferOnlyInCaseOrSpacesCountAsOne() {
        fail("1.1.1.1", "A@Example.com");
        fail("1.1.1.1", " a@example.com ");
        fail("1.1.1.1", "a@EXAMPLE.com");

        assertThatThrownBy(() -> attempt("1.1.1.1", "a@example.com", true))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void anAddressTryingManyEmailsIsBlockedForEveryEmail() {
        for (int i = 0; i < 5; i++) {
            fail("1.1.1.1", "user" + i + "@example.com"); // each email is under its own limit
        }

        assertThatThrownBy(() -> attempt("1.1.1.1", "someone-new@example.com", true))
                .isInstanceOf(TooManyAttemptsException.class);
        assertThat(attempt("3.3.3.3", "someone-new@example.com", true)).isEqualTo("token");
    }

    @Test
    void mostlyCorrectLoginsNeverBuildUpTowardTheAddressLimit() {
        for (int i = 0; i < 20; i++) {
            attempt("1.1.1.1", "a@example.com", true);
        }
        fail("1.1.1.1", "a@example.com");

        assertThat(attempt("1.1.1.1", "a@example.com", true)).isEqualTo("token");
    }

    @Test
    void merchantAndAdminLoginsCountTheAccountSeparately() {
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> limiter.guard("admin", "1.1.1.1", "a@example.com", () -> {
                throw new BadCredentialsException();
            })).isInstanceOf(BadCredentialsException.class);
        }

        assertThat(attempt("1.1.1.1", "a@example.com", true)).isEqualTo("token");
    }
}
