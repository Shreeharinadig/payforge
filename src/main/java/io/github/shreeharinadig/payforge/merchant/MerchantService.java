package io.github.shreeharinadig.payforge.merchant;

import io.github.shreeharinadig.payforge.common.error.ResourceNotFoundException;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantPatchRequest;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantRequest;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Business logic. It knows nothing about HTTP. */
@Service
public class MerchantService {

    private final MerchantRepository repository;

    public MerchantService(MerchantRepository repository) {
        this.repository = repository;
    }

    public Merchant create(MerchantRequest request) {
        Merchant merchant = new Merchant(UUID.randomUUID(), request.name(),
                normaliseEmail(request.email()), request.settlementCurrency(), Instant.now());
        return repository.create(merchant);
    }

    public Merchant get(UUID id) {
        return repository.findById(id).orElseThrow(() -> notFound(id));
    }

    /** @param nameFilter optional text that the name must contain, ignoring case */
    public List<Merchant> list(String nameFilter) {
        String wanted = nameFilter == null ? "" : nameFilter.strip().toLowerCase(Locale.ROOT);
        return repository.findAll().stream()
                .filter(merchant -> merchant.name().toLowerCase(Locale.ROOT).contains(wanted))
                .toList();
    }

    public Merchant replace(UUID id, MerchantRequest request) {
        return repository.update(id, current -> current.withDetails(
                        request.name(), normaliseEmail(request.email()), request.settlementCurrency()))
                .orElseThrow(() -> notFound(id));
    }

    public Merchant patch(UUID id, MerchantPatchRequest request) {
        return repository.update(id, current -> current.withDetails(
                        Objects.requireNonNullElse(request.name(), current.name()),
                        request.email() == null ? current.email() : normaliseEmail(request.email()),
                        Objects.requireNonNullElse(request.settlementCurrency(), current.settlementCurrency())))
                .orElseThrow(() -> notFound(id));
    }

    public void delete(UUID id) {
        if (!repository.deleteById(id)) {
            throw notFound(id);
        }
    }

    // PayForge treats emails that differ only by letter case as the same.
    private static String normaliseEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    private static ResourceNotFoundException notFound(UUID id) {
        return new ResourceNotFoundException("Merchant " + id + " was not found");
    }
}
