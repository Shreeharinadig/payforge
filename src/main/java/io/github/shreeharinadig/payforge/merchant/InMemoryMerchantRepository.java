package io.github.shreeharinadig.payforge.merchant;

import io.github.shreeharinadig.payforge.common.error.DuplicateResourceException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Repository;

/**
 * Temporary storage in memory. All data is lost when the app stops.
 *
 * Spring creates one instance that every request thread shares, and a plain map is not
 * thread-safe. Every method is {@code synchronized}, which also makes "check the email,
 * then save" one step. It works for a single running app only. In step 3 a database
 * unique constraint takes over.
 */
@Repository
public class InMemoryMerchantRepository implements MerchantRepository {

    // LinkedHashMap keeps the order in which merchants were added.
    private final Map<UUID, Merchant> merchants = new LinkedHashMap<>();

    @Override
    public synchronized Merchant create(Merchant merchant) {
        requireUnusedEmail(merchant);
        merchants.put(merchant.id(), merchant);
        return merchant;
    }

    @Override
    public synchronized Optional<Merchant> update(UUID id, UnaryOperator<Merchant> change) {
        Merchant current = merchants.get(id);
        if (current == null) {
            return Optional.empty();
        }
        Merchant updated = change.apply(current);
        requireUnusedEmail(updated);
        merchants.put(id, updated);
        return Optional.of(updated);
    }

    @Override
    public synchronized Optional<Merchant> findById(UUID id) {
        return Optional.ofNullable(merchants.get(id));
    }

    @Override
    public synchronized List<Merchant> findAll() {
        return new ArrayList<>(merchants.values()); // a copy, so callers cannot change the store
    }

    @Override
    public synchronized boolean deleteById(UUID id) {
        return merchants.remove(id) != null;
    }

    private void requireUnusedEmail(Merchant candidate) {
        boolean taken = merchants.values().stream()
                .anyMatch(other -> !other.id().equals(candidate.id())
                        && other.email().equals(candidate.email()));
        if (taken) {
            throw new DuplicateResourceException("A merchant with this email already exists");
        }
    }
}
