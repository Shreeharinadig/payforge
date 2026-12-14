package io.github.shreeharinadig.payforge.payment;

import io.github.shreeharinadig.payforge.bank.BankChargeRequest;
import io.github.shreeharinadig.payforge.bank.BankGateway;
import io.github.shreeharinadig.payforge.bank.BankResponse;
import io.github.shreeharinadig.payforge.payment.dto.PaymentRequest;
import io.github.shreeharinadig.payforge.payment.dto.PaymentResponse;
import java.util.UUID;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Takes a payment through three steps. This class has no transaction of its own.
 *
 *   1. save a PROCESSING payment    (transaction, order row locked)
 *   2. ask the bank                 (no transaction, nothing locked)
 *   3. save the bank's answer       (transaction)
 *
 * It is a separate class from {@link PaymentService} because Spring starts transactions through
 * a proxy, and a method that calls another method of its own class skips the proxy.
 *
 * Known gap: if the app stops between steps 1 and 3, the payment stays PROCESSING and nothing
 * repairs it yet. That belongs to the reliability stage.
 */
@Service
public class PaymentProcessor {

    private static final Logger log = LoggerFactory.getLogger(PaymentProcessor.class);

    private final PaymentService payments;
    private final BankGateway bank;

    private final MeterRegistry meters;

    public PaymentProcessor(PaymentService payments, BankGateway bank, MeterRegistry meters) {
        this.meters = meters;
        this.payments = payments;
        this.bank = bank;
    }

    public PaymentResponse pay(UUID orderId, PaymentRequest request, String idempotencyKey) {
        PaymentService.Started started = payments.begin(orderId, request, idempotencyKey);
        if (started.replayed()) {
            return payments.get(started.paymentId());
        }
        PaymentResponse result = payments.finish(started.paymentId(), askBank(started.charge()));
        // Recorded after the result is committed, so a rolled back payment is not counted.
        log.info("Payment {} for order {} is {}", result.id(), orderId, result.status());
        meters.counter("payforge.payments", "status", result.status().name()).increment();
        return result;
    }

    private BankResponse askBank(BankChargeRequest charge) {
        try {
            return bank.charge(charge);
        } catch (RuntimeException ex) {
            // If the call itself broke, we do not know whether the bank took the money.
            log.warn("Bank call failed for payment {}; marking the result UNKNOWN", charge.paymentId(), ex);
            return new BankResponse(BankResponse.Status.UNKNOWN, null);
        }
    }
}
