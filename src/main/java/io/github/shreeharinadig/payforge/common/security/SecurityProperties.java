package io.github.shreeharinadig.payforge.common.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under {@code payforge.security.*}.
 *
 * @param jwtSecret     signs the tokens. If empty, a random key is made at each start
 * @param tokenLifetime how long a token is accepted
 * @param requireSecret if true, the app refuses to start without a jwtSecret (the prod profile)
 */
@ConfigurationProperties("payforge.security")
public record SecurityProperties(
        @DefaultValue("") String jwtSecret,
        @DefaultValue("1h") Duration tokenLifetime,
        @DefaultValue("false") boolean requireSecret) {
}
