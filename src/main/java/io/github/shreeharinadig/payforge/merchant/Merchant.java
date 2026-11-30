package io.github.shreeharinadig.payforge.merchant;

import java.time.Instant;
import java.util.UUID;

/**
 * A merchant inside the application. It is immutable: a change produces a new object.
 * In step 3 this becomes a JPA entity.
 */
public record Merchant(UUID id, String name, String email, String settlementCurrency, Instant createdAt) {

    /** Returns a copy with new details. The id and creation time never change. */
    public Merchant withDetails(String newName, String newEmail, String newCurrency) {
        return new Merchant(id, newName, newEmail, newCurrency, createdAt);
    }
}
