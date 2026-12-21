package io.github.shreeharinadig.payforge.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.shreeharinadig.payforge.order.Order;
import io.github.shreeharinadig.payforge.order.OrderStatus;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Plain unit tests: an order or payment refuses a change that makes no sense. */
class StateTransitionTest {

    private static Order order() {
        return new Order(UUID.randomUUID(), 1_000, "INR", null);
    }

    @Test
    void anOrderCanBePaidOnlyOnce() {
        Order order = order();
        order.markPaid();

        assertThat(order.status()).isEqualTo(OrderStatus.PAID);
        assertThatThrownBy(order::markPaid).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aPaymentCopiesTheOrderAndStartsProcessing() {
        Order order = order();
        Payment payment = new Payment(order, PaymentMethod.CARD);

        assertThat(payment.status()).isEqualTo(PaymentStatus.PROCESSING);
        assertThat(payment.amountMinor()).isEqualTo(1_000);
        assertThat(payment.currency()).isEqualTo("INR");
    }

    @Test
    void aPaymentLeavesProcessingOnlyOnce() {
        Payment captured = new Payment(order(), PaymentMethod.CARD);
        captured.markCaptured("REF-1");
        assertThatThrownBy(captured::markFailed).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(captured::markUnknown).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> captured.markCaptured("REF-2")).isInstanceOf(IllegalStateException.class);

        Payment unknown = new Payment(order(), PaymentMethod.UPI);
        unknown.markUnknown();
        assertThatThrownBy(unknown::markFailed).isInstanceOf(IllegalStateException.class);
        assertThat(unknown.status()).isEqualTo(PaymentStatus.UNKNOWN);
    }
}
