package io.github.shreeharinadig.payforge.bank;

import org.springframework.stereotype.Component;

/**
 * A fake bank with predictable rules, so every outcome can be tested on demand.
 *
 * {@code @Component} makes Spring create and manage an instance (a bean), one by default.
 * Spring passes the settings into the constructor: this is constructor injection.
 */
@Component
public class SimulatedBankGateway implements BankGateway {

    private final BankSimulatorProperties properties;

    public SimulatedBankGateway(BankSimulatorProperties properties) {
        this.properties = properties;
    }

    @Override
    public BankResponse charge(BankChargeRequest request) {
        // The timeout rule is checked first, so it wins if both rules match.
        if (request.amountMinor() == properties.timeoutAmountMinor()) {
            return new BankResponse(BankResponse.Status.UNKNOWN, null);
        }
        if (request.amountMinor() > properties.declineAboveMinor()) {
            return new BankResponse(BankResponse.Status.DECLINED, null);
        }
        return new BankResponse(BankResponse.Status.APPROVED, "SIM-" + request.paymentId());
    }
}
