package io.github.shreeharinadig.payforge.payment;

import io.github.shreeharinadig.payforge.common.error.InvalidStateException;
import io.github.shreeharinadig.payforge.common.error.ResourceNotFoundException;
import io.github.shreeharinadig.payforge.common.error.UnprocessableException;
import io.github.shreeharinadig.payforge.common.idempotency.IdempotencyService;
import io.github.shreeharinadig.payforge.common.security.CurrentCaller;
import io.github.shreeharinadig.payforge.ledger.LedgerService;
import io.github.shreeharinadig.payforge.payment.dto.RefundRequest;
import io.github.shreeharinadig.payforge.payment.dto.RefundResponse;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class RefundService {

    public static final String REFUND_EXCEEDS_PAYMENT = "REFUND_EXCEEDS_PAYMENT";

    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final LedgerService ledger;
    private final IdempotencyService idempotency;

    private final CurrentCaller caller;

    public RefundService(PaymentRepository payments, RefundRepository refunds,
                         LedgerService ledger, IdempotencyService idempotency,
                         CurrentCaller caller) {
        this.caller = caller;
        this.payments = payments;
        this.refunds = refunds;
        this.ledger = ledger;
        this.idempotency = idempotency;
    }

    /**
     * Rule R3: refunds never add up to more than the captured amount, even when several
     * arrive at once. The payment row is locked first, so simultaneous refunds for one payment
     * take turns, and each one adds up the refunds of the ones before it.
     */
    public RefundResponse refund(UUID paymentId, RefundRequest request, String key) {
        Payment payment = payments.findWithLockById(paymentId)
                .filter(found -> caller.canAccess(found.order().merchantId()))
                .orElseThrow(() -> new ResourceNotFoundException("Payment " + paymentId + " was not found"));
        UUID merchantId = payment.order().merchantId();
        long amount = request.amountMinor();
        String hash = IdempotencyService.fingerprint("REFUND", paymentId.toString(), Long.toString(amount));

        Optional<UUID> previous = idempotency.findPrevious(merchantId, key, hash);
        if (previous.isPresent()) {
            return RefundResponse.from(refunds.findById(previous.get()).orElseThrow());
        }
        if (payment.status() != PaymentStatus.CAPTURED) {
            throw new InvalidStateException("Only a captured payment can be refunded");
        }
        long remaining = payment.amountMinor() - refunds.totalRefunded(paymentId);
        if (amount > remaining) {
            throw new UnprocessableException(REFUND_EXCEEDS_PAYMENT,
                    "Cannot refund " + amount + ". Only " + remaining + " is left to refund");
        }

        Refund refund = refunds.save(new Refund(payment, amount));
        ledger.recordRefund(refund.id(), merchantId, amount, payment.currency());
        idempotency.remember(merchantId, key, hash, refund.id());
        return RefundResponse.from(refund);
    }
}
