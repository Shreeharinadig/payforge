package io.github.shreeharinadig.payforge.merchant;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Where merchants are stored. The service does not know how. */
public interface MerchantRepository {

    /** Adds a new merchant. Throws {@link io.github.shreeharinadig.payforge.common.error.DuplicateResourceException} if the email is taken. */
    Merchant create(Merchant merchant);

    /**
     * Applies a change to a stored merchant as one step, so two simultaneous updates
     * cannot overwrite each other's work. Empty if the merchant does not exist.
     */
    Optional<Merchant> update(UUID id, UnaryOperator<Merchant> change);

    Optional<Merchant> findById(UUID id);

    List<Merchant> findAll();

    /** @return true if a merchant was removed */
    boolean deleteById(UUID id);
}
