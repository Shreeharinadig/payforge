package io.github.shreeharinadig.payforge.order;

import io.github.shreeharinadig.payforge.common.audit.Auditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** A request for a merchant to be paid a certain amount. */
@Entity
@Table(name = "orders") // "order" is a reserved word in SQL
public class Order extends Auditable {

    @Id
    private UUID id;

    // A plain id for now. JPA relationships come in step 4.
    @Column(name = "merchant_id", updatable = false)
    private UUID merchantId;

    @Column(name = "amount_minor", updatable = false)
    private long amountMinor; // paise or cents, never a decimal type (rule R1)

    @Column(updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING) // store the name "CREATED", not its position number
    private OrderStatus status;

    @Column(updatable = false)
    private String receipt; // the merchant's own reference, optional

    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Version
    private Long version;

    protected Order() {
        // for Hibernate only
    }

    public Order(UUID merchantId, long amountMinor, String currency, String receipt) {
        this.id = UUID.randomUUID();
        this.merchantId = merchantId;
        this.amountMinor = amountMinor;
        this.currency = currency;
        this.receipt = receipt;
        this.status = OrderStatus.CREATED;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    /** Called when the bank has approved the payment. An order is paid only once (rule R2). */
    public void markPaid() {
        if (status != OrderStatus.CREATED) {
            throw new IllegalStateException("Order " + id + " is " + status + ", not CREATED");
        }
        this.status = OrderStatus.PAID;
    }

    public UUID id() {
        return id;
    }

    public UUID merchantId() {
        return merchantId;
    }

    public long amountMinor() {
        return amountMinor;
    }

    public String currency() {
        return currency;
    }

    public OrderStatus status() {
        return status;
    }

    public String receipt() {
        return receipt;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
