package io.github.shreeharinadig.payforge.merchant;

import io.github.shreeharinadig.payforge.common.audit.Auditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * A row in the {@code merchant} table. A JPA entity cannot be a record: Hibernate needs a
 * constructor without arguments and fields it can set.
 */
@Entity
@Table(name = "merchant")
public class Merchant extends Auditable {

    @Id
    private UUID id;

    private String name;

    private String email;

    @Column(name = "settlement_currency")
    private String settlementCurrency;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    // Hibernate raises this on every update and refuses to save over a newer version.
    // It is null until the first save, which is also how Spring Data knows the object is new.
    @Version
    private Long version;

    protected Merchant() {
        // for Hibernate only
    }

    public Merchant(String name, String email, String settlementCurrency) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.email = email;
        this.settlementCurrency = settlementCurrency;
        // PostgreSQL keeps microseconds. Cut here so create and later reads show the same time.
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    /** Changes the editable details. The id and creation time never change. */
    public void changeDetails(String newName, String newEmail, String newCurrency) {
        this.name = newName;
        this.email = newEmail;
        this.settlementCurrency = newCurrency;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }

    public String settlementCurrency() {
        return settlementCurrency;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
