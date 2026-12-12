package io.github.shreeharinadig.payforge.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Money given back from a captured payment. One payment can have several refunds. */
@Entity
@Immutable
@Table(name = "refund")
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Column(name = "amount_minor")
    private long amountMinor;

    @Column(name = "created_at")
    private Instant createdAt;

    protected Refund() {
        // for Hibernate only
    }

    public Refund(Payment payment, long amountMinor) {
        this.payment = payment;
        this.amountMinor = amountMinor;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID id() {
        return id;
    }

    public Payment payment() {
        return payment;
    }

    public long amountMinor() {
        return amountMinor;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
