package io.github.shreeharinadig.payforge.merchant;

import io.github.shreeharinadig.payforge.common.error.DatabaseConstraints;
import io.github.shreeharinadig.payforge.common.error.DuplicateResourceException;
import io.github.shreeharinadig.payforge.common.error.ResourceInUseException;
import io.github.shreeharinadig.payforge.common.error.ResourceNotFoundException;
import io.github.shreeharinadig.payforge.common.security.CurrentCaller;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantPatchRequest;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantRequest;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Business logic. It knows nothing about HTTP. */
@Service
@Transactional(readOnly = true) // the default for this class; methods that write override it
public class MerchantService {

    private final MerchantRepository repository;

    private final CurrentCaller caller;

    public MerchantService(MerchantRepository repository, CurrentCaller caller) {
        this.caller = caller;
        this.repository = repository;
    }

    @Transactional
    public Merchant create(MerchantRequest request) {
        Merchant merchant = new Merchant(request.name(),
                normaliseEmail(request.email()), request.settlementCurrency());
        repository.save(merchant);
        flushChecked();
        return merchant;
    }

    /** Another merchant's record is reported as not found (rule R8). */
    public Merchant get(UUID id) {
        if (!caller.canAccess(id)) {
            throw notFound(id);
        }
        return repository.findById(id).orElseThrow(() -> notFound(id));
    }

    /** @param nameFilter optional text that the name must contain, ignoring case */
    public Page<Merchant> list(String nameFilter, Pageable pageable) {
        String wanted = nameFilter == null ? "" : nameFilter.strip();
        return repository.findByNameContainingIgnoreCase(wanted, pageable);
    }

    @Transactional
    public Merchant replace(UUID id, MerchantRequest request) {
        Merchant merchant = get(id);
        merchant.changeDetails(request.name(),
                normaliseEmail(request.email()), request.settlementCurrency());
        // No save() call: Hibernate notices the change to a loaded entity ("dirty checking").
        flushChecked();
        return merchant;
    }

    @Transactional
    public Merchant patch(UUID id, MerchantPatchRequest request) {
        Merchant merchant = get(id);
        merchant.changeDetails(
                Objects.requireNonNullElse(request.name(), merchant.name()),
                request.email() == null ? merchant.email() : normaliseEmail(request.email()),
                Objects.requireNonNullElse(request.settlementCurrency(), merchant.settlementCurrency()));
        flushChecked();
        return merchant;
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(get(id));
        try {
            repository.flush();
        } catch (DataIntegrityViolationException ex) {
            if (DatabaseConstraints.isViolationOf(ex, "fk_orders_merchant")) {
                throw new ResourceInUseException("A merchant with orders cannot be deleted");
            }
            throw ex;
        }
    }

    // flush() sends the SQL now, so a broken constraint can be handled here
    // and not later, at commit time.
    private void flushChecked() {
        try {
            repository.flush();
        } catch (DataIntegrityViolationException ex) {
            if (DatabaseConstraints.isViolationOf(ex, "uq_merchant_email")) {
                throw new DuplicateResourceException("A merchant with this email already exists");
            }
            throw ex;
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
