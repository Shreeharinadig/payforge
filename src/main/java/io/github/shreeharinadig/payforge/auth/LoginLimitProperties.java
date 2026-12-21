package io.github.shreeharinadig.payforge.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under {@code payforge.login-limit.*}.
 *
 * @param perAccount failed logins allowed for one email from one address in the window
 * @param perAddress failed logins allowed from one address, whatever the email
 * @param window     how long failures are counted, and how long a block lasts
 */
@ConfigurationProperties("payforge.login-limit")
public record LoginLimitProperties(
        @DefaultValue("5") int perAccount,
        @DefaultValue("30") int perAddress,
        @DefaultValue("15m") Duration window) {
}
