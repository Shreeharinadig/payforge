package io.github.shreeharinadig.payforge.payment.dto;

import io.github.shreeharinadig.payforge.payment.Payment;
import io.github.shreeharinadig.payforge.payment.PaymentMethod;
import io.github.shreeharinadig.payforge.payment.PaymentStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * @param refundedMinor how much of the payment has been refunded so far
 * @param needsReview   the bank could not be got to say what happened; a person should check
 */
public record PaymentResponse(UUID id, UUID orderId, UUID merchantId, long amountMinor, String currency,
                              PaymentMethod method, PaymentStatus status, String bankReference,
                              long refundedMinor, boolean needsReview, Instant createdAt) {

    /**
     * Reads the order through the payment, so call it inside a transaction: with
     * open-in-view off, a lazy order cannot be loaded after the transaction has ended.
     */
    public static PaymentResponse from(Payment payment, long refundedMinor) {
        return new PaymentResponse(payment.id(), payment.order().id(), payment.order().merchantId(),
                payment.amountMinor(), payment.currency(), payment.method(), payment.status(),
                payment.bankReference(), refundedMinor, payment.needsReview(), payment.createdAt());
    }
}
