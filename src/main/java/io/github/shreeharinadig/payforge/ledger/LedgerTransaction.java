package io.github.shreeharinadig.payforge.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * One money movement. {@code @Immutable} tells Hibernate never to update it, and a database
 * trigger (see V5) refuses updates and deletes even from other code.
 */
@Entity
@Immutable
@Table(name = "ledger_transaction")
public class LedgerTransaction {

    // Hibernate generates the id on the first save, so a new object starts with a null id.
    // Because the id starts out null, Spring Data knows the object is new and inserts it.
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    private LedgerType type;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "created_at")
    private Instant createdAt;

    protected LedgerTransaction() {
        // for Hibernate only
    }

    public LedgerTransaction(LedgerType type, UUID referenceId) {
        this.type = type;
        this.referenceId = referenceId;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID id() {
        return id;
    }
}
