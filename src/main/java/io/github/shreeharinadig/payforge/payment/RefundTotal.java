package io.github.shreeharinadig.payforge.payment;

import java.util.UUID;

/** The result of one grouped query: how much has been refunded for one payment. */
public record RefundTotal(UUID paymentId, Long totalMinor) {
}
