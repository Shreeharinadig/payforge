package io.github.shreeharinadig.payforge.bank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Typed settings read from {@code payforge.bank.*} in application.yml.
 *
 * @param declineAboveMinor  charges above this amount are declined
 * @param timeoutAmountMinor a charge of exactly this amount gets no definite answer
 */
@ConfigurationProperties("payforge.bank")
public record BankSimulatorProperties(
        @DefaultValue("10000000") long declineAboveMinor,
        @DefaultValue("99999") long timeoutAmountMinor) {
}
