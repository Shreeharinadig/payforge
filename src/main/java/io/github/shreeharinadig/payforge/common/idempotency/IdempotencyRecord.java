package io.github.shreeharinadig.payforge.common.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Remembers what an Idempotency-Key was first used for, and what it created. */
@Entity
@Immutable
@Table(name = "idempotency_record")
public class IdempotencyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "merchant_id")
    private UUID merchantId;

    @Column(name = "idempotency_key")
    private String idempotencyKey;

    @Column(name = "request_hash")
    private String requestHash;

    @Column(name = "resource_id")
    private UUID resourceId;

    @Column(name = "created_at")
    private Instant createdAt;

    protected IdempotencyRecord() {
        // for Hibernate only
    }

    public IdempotencyRecord(UUID merchantId, String idempotencyKey, String requestHash, UUID resourceId) {
        this.merchantId = merchantId;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.resourceId = resourceId;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public String requestHash() {
        return requestHash;
    }

    public UUID resourceId() {
        return resourceId;
    }
}
