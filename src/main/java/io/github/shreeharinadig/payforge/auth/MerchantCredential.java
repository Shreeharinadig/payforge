package io.github.shreeharinadig.payforge.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** A merchant's password, stored only as a BCrypt hash. */
@Entity
@Table(name = "merchant_credential")
public class MerchantCredential {

    @Id
    @Column(name = "merchant_id")
    private UUID merchantId;

    @Column(name = "password_hash")
    private String passwordHash;

    protected MerchantCredential() {
        // for Hibernate only
    }

    public MerchantCredential(UUID merchantId, String passwordHash) {
        this.merchantId = merchantId;
        this.passwordHash = passwordHash;
    }

    String passwordHash() {
        return passwordHash;
    }
}
