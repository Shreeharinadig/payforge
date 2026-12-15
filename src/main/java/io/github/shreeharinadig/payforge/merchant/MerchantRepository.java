package io.github.shreeharinadig.payforge.merchant;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data creates the implementation while the app starts. save, findById, delete and
 * others come from {@link JpaRepository}.
 */
public interface MerchantRepository extends JpaRepository<Merchant, UUID> {

    /** Emails are stored in lower case. */
    java.util.Optional<Merchant> findByEmail(String email);

    // The query is derived from the method name.
    Page<Merchant> findByNameContainingIgnoreCase(String name, Pageable pageable);
}
