package io.github.shreeharinadig.payforge.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** One line of a ledger transaction: an amount moved into or out of an account. */
@Entity
@Immutable
@Table(name = "ledger_entry")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "transaction_id")
    private UUID transactionId;

    private String account;

    @Enumerated(EnumType.STRING)
    private Direction direction;

    @Column(name = "amount_minor")
    private long amountMinor;

    private String currency;

    protected LedgerEntry() {
        // for Hibernate only
    }

    public LedgerEntry(UUID transactionId, String account, Direction direction,
                       long amountMinor, String currency) {
        this.transactionId = transactionId;
        this.account = account;
        this.direction = direction;
        this.amountMinor = amountMinor;
        this.currency = currency;
    }
}
