package io.github.shreeharinadig.payforge.payment;

/**
 * PROCESSING: saved, the bank has not answered yet.
 * CAPTURED:   the bank approved. The money is ours to pay out to the merchant.
 * FAILED:     the bank declined. The customer may try again.
 * UNKNOWN:    the bank gave no answer, so nobody knows whether money moved (rule R7).
 *             We do not guess. Asking the bank again later can resolve it.
 */
public enum PaymentStatus {
    PROCESSING,
    CAPTURED,
    FAILED,
    UNKNOWN
}
