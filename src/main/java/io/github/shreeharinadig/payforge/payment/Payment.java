package io.github.shreeharinadig.payforge.payment;

import io.github.shreeharinadig.payforge.order.Order;
import io.github.shreeharinadig.payforge.common.audit.Auditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** One attempt to pay for an order. */
@Entity
@Table(name = "payment")
public class Payment extends Auditable {

    @Id
    private UUID id;

    // Many payments can belong to one order. LAZY: the order is not loaded until it is used.
    // This is a real JPA relationship, unlike Order.merchantId, which is just an id.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", updatable = false)
    private Order order;

    @Column(name = "amount_minor", updatable = false)
    private long amountMinor;

    @Column(updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    @Column(name = "bank_reference")
    private String bankReference;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    // Written by the reconciliation job with a direct update, so Hibernate only reads it.
    @Column(name = "needs_review", insertable = false, updatable = false)
    private boolean needsReview;

    @Version
    private Long version;

    protected Payment() {
        // for Hibernate only
    }

    /** The amount and currency are copied from the order. The client cannot choose them. */
    public Payment(Order order, PaymentMethod method) {
        this.id = UUID.randomUUID();
        this.order = order;
        this.amountMinor = order.amountMinor();
        this.currency = order.currency();
        this.method = method;
        this.status = PaymentStatus.PROCESSING;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public void markCaptured(String bankReference) {
        requireProcessing();
        this.status = PaymentStatus.CAPTURED;
        this.bankReference = bankReference;
    }

    public void markFailed() {
        requireProcessing();
        this.status = PaymentStatus.FAILED;
    }

    public void markUnknown() {
        requireProcessing();
        this.status = PaymentStatus.UNKNOWN;
    }

    /** The bank's answer arrived late: an UNKNOWN payment turns out to have been approved. */
    public void resolveCaptured(String bankReference) {
        requireUnknown();
        this.status = PaymentStatus.CAPTURED;
        this.bankReference = bankReference;
    }

    /** An UNKNOWN payment turns out to have been declined. */
    public void resolveFailed() {
        requireUnknown();
        this.status = PaymentStatus.FAILED;
    }

    private void requireUnknown() {
        if (status != PaymentStatus.UNKNOWN) {
            throw new IllegalStateException("Payment " + id + " is " + status + ", not UNKNOWN");
        }
    }

    private void requireProcessing() {
        if (status != PaymentStatus.PROCESSING) {
            throw new IllegalStateException("Payment " + id + " is " + status + ", not PROCESSING");
        }
    }

    public UUID id() {
        return id;
    }

    public Order order() {
        return order;
    }

    public long amountMinor() {
        return amountMinor;
    }

    public String currency() {
        return currency;
    }

    public PaymentMethod method() {
        return method;
    }

    public PaymentStatus status() {
        return status;
    }

    public String bankReference() {
        return bankReference;
    }

    /** True when the job gave up and the payment is still unfinished. */
    public boolean needsReview() {
        return needsReview
                && (status == PaymentStatus.PROCESSING || status == PaymentStatus.UNKNOWN);
    }

    public Instant createdAt() {
        return createdAt;
    }
}
