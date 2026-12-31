package io.github.shreeharinadig.payforge.payment;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for {@code payforge.reconciliation.*}.
 *
 * @param enabled   whether the job runs on a timer
 * @param interval  pause between runs
 * @param minAge    how old an unfinished payment must be, well above the bank timeouts, so a
 *                  payment still being processed normally is left alone
 * @param batchSize most payments checked in one run
 * @param maxBackoff  longest wait between two checks of one payment; the wait starts at the
 *                    interval and doubles after each check
 * @param maxAttempts checks before the job gives up and marks the payment for review
 */
@ConfigurationProperties("payforge.reconciliation")
public record ReconciliationProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("1m") Duration interval,
        @DefaultValue("1m") Duration minAge,
        @DefaultValue("50") int batchSize,
        @DefaultValue("1h") Duration maxBackoff,
        @DefaultValue("8") int maxAttempts) {
}
