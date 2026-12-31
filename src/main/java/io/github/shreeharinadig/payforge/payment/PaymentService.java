package io.github.shreeharinadig.payforge.payment;

import io.github.shreeharinadig.payforge.bank.BankChargeRequest;
import io.github.shreeharinadig.payforge.bank.BankResponse;
import io.github.shreeharinadig.payforge.common.api.PageResponse;
import io.github.shreeharinadig.payforge.common.error.InvalidStateException;
import io.github.shreeharinadig.payforge.common.error.ResourceNotFoundException;
import io.github.shreeharinadig.payforge.common.idempotency.IdempotencyService;
import io.github.shreeharinadig.payforge.common.security.CurrentCaller;
import io.github.shreeharinadig.payforge.ledger.LedgerService;
import io.github.shreeharinadig.payforge.order.Order;
import io.github.shreeharinadig.payforge.order.OrderService;
import io.github.shreeharinadig.payforge.payment.dto.PaymentRequest;
import io.github.shreeharinadig.payforge.payment.dto.PaymentResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The database steps of a payment. {@link PaymentProcessor} runs them in order and talks to the
 * bank in between. The methods are separate transactions on purpose: no row is locked while we
 * wait for the bank.
 */
@Service
public class PaymentService {

    /** An order cannot be paid again while one of its payments is in one of these states. */
    private static final List<PaymentStatus> LIVE =
            List.of(PaymentStatus.PROCESSING, PaymentStatus.CAPTURED, PaymentStatus.UNKNOWN);

    /**
     * @param replayed true if this Idempotency-Key was used before, so nothing new was created
     * @param charge   what to ask the bank for, or null when replayed
     */
    public record Started(UUID paymentId, boolean replayed, BankChargeRequest charge) {
    }

    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final OrderService orders;
    private final LedgerService ledger;
    private final IdempotencyService idempotency;

    private final CurrentCaller caller;

    public PaymentService(PaymentRepository payments, RefundRepository refunds, OrderService orders,
                          LedgerService ledger, IdempotencyService idempotency,
                          CurrentCaller caller) {
        this.caller = caller;
        this.payments = payments;
        this.refunds = refunds;
        this.orders = orders;
        this.ledger = ledger;
        this.idempotency = idempotency;
    }

    /**
     * Phase 1. Locks the order, so a second payment for it waits here, then saves a PROCESSING
     * payment and remembers the Idempotency-Key. The lock ends when this transaction commits.
     */
    @Transactional
    public Started begin(UUID orderId, PaymentRequest request, String key) {
        Order order = orders.lockById(orderId);
        String hash = IdempotencyService.fingerprint("PAY", orderId.toString(), request.method().name());

        Optional<UUID> previous = idempotency.findPrevious(order.merchantId(), key, hash);
        if (previous.isPresent()) {
            return new Started(previous.get(), true, null);
        }
        if (payments.existsByOrderIdAndStatusIn(orderId, LIVE)) {
            throw new InvalidStateException(
                    "This order already has a payment that is in progress, unknown or captured");
        }

        Payment payment = payments.save(new Payment(order, request.method()));
        idempotency.remember(order.merchantId(), key, hash, payment.id());
        return new Started(payment.id(), false, new BankChargeRequest(payment.id(), payment.amountMinor()));
    }

    /** Before asking the bank: the payment must be the caller's and still UNKNOWN. */
    @Transactional(readOnly = true)
    public void requireResolvable(UUID id) {
        PaymentResponse payment = get(id);
        if (payment.status() != PaymentStatus.UNKNOWN) {
            throw new InvalidStateException("Only an UNKNOWN payment can be resolved, this one is "
                    + payment.status());
        }
    }

    /**
     * Records what the bank said, whether it arrived at once, or later through a resolve or the
     * reconciliation job. An approved payment, the order becoming PAID and the ledger entries are
     * saved in this one transaction. The row is locked and its status checked, so whoever comes
     * second changes nothing. No answer makes a PROCESSING payment UNKNOWN (rule R7).
     */
    @Transactional
    public PaymentResponse record(UUID paymentId, BankResponse result) {
        Payment payment = payments.findWithLockById(paymentId)
                .orElseThrow(() -> new IllegalStateException("Payment " + paymentId + " disappeared"));
        boolean processing = payment.status() == PaymentStatus.PROCESSING;
        if (processing || payment.status() == PaymentStatus.UNKNOWN) {
            switch (result.status()) {
                case APPROVED -> {
                    if (processing) {
                        payment.markCaptured(result.reference());
                    } else {
                        payment.resolveCaptured(result.reference());
                    }
                    payment.order().markPaid();
                    ledger.recordPaymentCaptured(payment.id(), payment.order().merchantId(),
                            payment.amountMinor(), payment.currency());
                }
                case DECLINED -> {
                    if (processing) {
                        payment.markFailed();
                    } else {
                        payment.resolveFailed();
                    }
                }
                case UNKNOWN -> {
                    if (processing) {
                        payment.markUnknown();
                    }
                }
            }
        }
        return PaymentResponse.from(payment, refunds.totalRefunded(paymentId));
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(UUID id) {
        Payment payment = payments.findById(id)
                .filter(found -> caller.canAccess(found.order().merchantId()))
                .orElseThrow(() -> new ResourceNotFoundException("Payment " + id + " was not found"));
        return PaymentResponse.from(payment, refunds.totalRefunded(id));
    }

    /**
     * Either filter may be null. The page is turned into responses here, inside the transaction,
     * because the response reads each payment's order.
     */
    @Transactional(readOnly = true)
    public PageResponse<PaymentResponse> list(UUID orderId, PaymentStatus status, Pageable pageable) {
        List<Specification<Payment>> filters = new ArrayList<>();
        if (orderId != null) {
            filters.add((payment, query, builder) -> builder.equal(payment.get("order").get("id"), orderId));
        }
        if (!caller.isAdmin()) {
            UUID own = caller.merchantId();
            filters.add((payment, query, builder) ->
                    builder.equal(payment.get("order").get("merchantId"), own));
        }
        if (status != null) {
            filters.add((payment, query, builder) -> builder.equal(payment.get("status"), status));
        }
        Page<Payment> page = payments.findAll(Specification.allOf(filters), pageable);

        // One query for the refund totals of the whole page, not one per payment.
        List<UUID> ids = page.getContent().stream().map(Payment::id).toList();
        Map<UUID, Long> refunded = ids.isEmpty() ? Map.of()
                : refunds.totalsFor(ids).stream()
                        .collect(Collectors.toMap(RefundTotal::paymentId, RefundTotal::totalMinor));

        return PageResponse.from(page,
                (Function<Payment, PaymentResponse>) payment ->
                        PaymentResponse.from(payment, refunded.getOrDefault(payment.id(), 0L)));
    }
}
