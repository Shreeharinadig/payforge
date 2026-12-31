package io.github.shreeharinadig.payforge.bank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Typed settings read from {@code payforge.bank.*} in application.yml.
 *
 * @param declineAboveMinor  charges above this amount are declined
 * @param timeoutAmountMinor a charge of exactly this amount is approved, but the answer is lost
 * @param timeoutDeclinedAmountMinor the same, but the bank declined it
 */
@ConfigurationProperties("payforge.bank")
public record BankSimulatorProperties(
        @DefaultValue("10000000") long declineAboveMinor,
        @DefaultValue("99999") long timeoutAmountMinor,
        @DefaultValue("99998") long timeoutDeclinedAmountMinor) {
}
