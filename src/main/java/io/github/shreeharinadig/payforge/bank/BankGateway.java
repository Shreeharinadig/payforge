package io.github.shreeharinadig.payforge.bank;

import java.util.UUID;

/**
 * What PayForge needs from a bank. Callers depend on this interface, not on a particular bank,
 * so the implementation can be replaced without changing them.
 */
public interface BankGateway {

    BankResponse charge(BankChargeRequest request);

    /**
     * Asks what happened to an earlier charge. This only reads: it never takes money. UNKNOWN
     * means the bank gave no answer, or has no record of the charge.
     */
    BankResponse status(UUID paymentId);
}
