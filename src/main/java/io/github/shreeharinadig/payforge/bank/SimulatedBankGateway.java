package io.github.shreeharinadig.payforge.bank;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * A fake bank with predictable rules, so every outcome can be tested on demand. It remembers each
 * charge, so it can be asked about one later. The memory is lost when the app restarts.
 *
 * {@code @Component} makes Spring create and manage an instance (a bean), one by default.
 * Spring passes the settings into the constructor: this is constructor injection.
 */
@Component
public class SimulatedBankGateway implements BankGateway {

    private final BankSimulatorProperties properties;
    private final Map<UUID, BankResponse> charges = new ConcurrentHashMap<>();

    public SimulatedBankGateway(BankSimulatorProperties properties) {
        this.properties = properties;
    }

    @Override
    public BankResponse charge(BankChargeRequest request) {
        boolean approvedButLost = request.amountMinor() == properties.timeoutAmountMinor();
        boolean declinedButLost = request.amountMinor() == properties.timeoutDeclinedAmountMinor();
        boolean declined = declinedButLost
                || (!approvedButLost && request.amountMinor() > properties.declineAboveMinor());

        BankResponse outcome = declined
                ? new BankResponse(BankResponse.Status.DECLINED, null)
                : new BankResponse(BankResponse.Status.APPROVED, "SIM-" + request.paymentId());
        charges.put(request.paymentId(), outcome);

        // The bank has decided, but for these two amounts the answer never reaches the caller.
        return approvedButLost || declinedButLost ? noAnswer() : outcome;
    }

    @Override
    public BankResponse status(UUID paymentId) {
        return charges.getOrDefault(paymentId, noAnswer());
    }

    private static BankResponse noAnswer() {
        return new BankResponse(BankResponse.Status.UNKNOWN, null);
    }
}
