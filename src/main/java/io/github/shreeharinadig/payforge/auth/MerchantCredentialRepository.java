package io.github.shreeharinadig.payforge.auth;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantCredentialRepository extends JpaRepository<MerchantCredential, UUID> {
}
