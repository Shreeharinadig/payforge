package io.github.shreeharinadig.payforge.bank;

/**
 * What PayForge needs from a bank. Callers depend on this interface, not on a particular bank,
 * so the implementation can be replaced without changing them.
 */
public interface BankGateway {

    BankResponse charge(BankChargeRequest request);
}
