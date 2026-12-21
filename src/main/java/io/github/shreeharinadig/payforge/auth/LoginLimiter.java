package io.github.shreeharinadig.payforge.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing. Only wrong passwords are counted, in two ways:
 *
 * <ul>
 *   <li>per account: one email, tried from one address (stops guessing one person's password)</li>
 *   <li>per address: any email, from one address (stops trying many emails)</li>
 * </ul>
 *
 * Once a count reaches its limit, every attempt from that source is refused until the window ends,
 * even with the right password. A correct login clears the account count, but not the address one.
 *
 * The counts are in memory: they are lost on restart and are not shared between several copies
 * of the app. The address is the one the server sees, so behind a proxy it must be configured to
 * read the real client address (see the README).
 */
@Component
public class LoginLimiter {

    private record Window(int failures, Instant start) {
    }

    private static final int PURGE_ABOVE = 10_000;

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final LoginLimitProperties limits;
    private final Clock clock;

    public LoginLimiter(LoginLimitProperties limits, Clock clock) {
        this.limits = limits;
        this.clock = clock;
    }

    /**
     * Runs one login attempt unless this source is blocked.
     *
     * @param scope "merchant" or "admin", so the two logins count separately per account
     * @return what the attempt returns
     * @throws TooManyAttemptsException if blocked
     * @throws BadCredentialsException  if the attempt failed (the failure is counted)
     */
    public <T> T guard(String scope, String address, String email, Supplier<T> attempt) {
        String account = scope + "|" + address + "|" + email.strip().toLowerCase(Locale.ROOT);
        String source = "address|" + address;
        Instant now = clock.instant();

        long wait = Math.max(secondsLeft(account, limits.perAccount(), now),
                secondsLeft(source, limits.perAddress(), now));
        if (wait > 0) {
            throw new TooManyAttemptsException(wait);
        }
        try {
            T result = attempt.get();
            windows.remove(account);
            return result;
        } catch (BadCredentialsException ex) {
            countFailure(account, now);
            countFailure(source, now);
            throw ex;
        }
    }

    private long secondsLeft(String key, int limit, Instant now) {
        Window window = windows.get(key);
        if (window == null) {
            return 0;
        }
        Instant end = window.start().plus(limits.window());
        if (!now.isBefore(end)) {
            windows.remove(key, window);
            return 0;
        }
        if (window.failures() < limit) {
            return 0;
        }
        return Math.max(1, Duration.between(now, end).toSeconds() + 1);
    }

    private void countFailure(String key, Instant now) {
        windows.compute(key, (k, old) -> old == null || !now.isBefore(old.start().plus(limits.window()))
                ? new Window(1, now)
                : new Window(old.failures() + 1, old.start()));
        if (windows.size() > PURGE_ABOVE) {
            windows.entrySet().removeIf(e -> !now.isBefore(e.getValue().start().plus(limits.window())));
        }
    }
}
