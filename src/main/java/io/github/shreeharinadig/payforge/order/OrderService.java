package io.github.shreeharinadig.payforge.order;

import io.github.shreeharinadig.payforge.common.error.DatabaseConstraints;
import io.github.shreeharinadig.payforge.common.error.ResourceNotFoundException;
import io.github.shreeharinadig.payforge.common.security.CurrentCaller;
import io.github.shreeharinadig.payforge.merchant.MerchantService;
import io.github.shreeharinadig.payforge.order.dto.OrderRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository repository;
    private final MerchantService merchants;

    private final CurrentCaller caller;

    public OrderService(OrderRepository repository, MerchantService merchants, CurrentCaller caller) {
        this.caller = caller;
        this.repository = repository;
        this.merchants = merchants;
    }

    @Transactional
    public Order create(OrderRequest request) {
        merchants.get(request.merchantId()); // "not found" if unknown or not the caller's own
        Order order = new Order(request.merchantId(), request.amountMinor(),
                request.currency(), request.receipt());
        try {
            return repository.saveAndFlush(order);
        } catch (DataIntegrityViolationException ex) {
            // The merchant was deleted between the check above and this insert.
            if (DatabaseConstraints.isViolationOf(ex, "fk_orders_merchant")) {
                throw new ResourceNotFoundException(
                        "Merchant " + request.merchantId() + " was not found");
            }
            throw ex;
        }
    }

    /**
     * Gets the order and locks it for the rest of the caller's transaction. Payments use this
     * so that two payments for one order cannot run at the same time (rule R2).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Order lockById(UUID id) {
        return owned(repository.findWithLockById(id), id);
    }

    public Order get(UUID id) {
        return owned(repository.findById(id), id);
    }

    private Order owned(Optional<Order> found, UUID id) {
        return found.filter(order -> caller.canAccess(order.merchantId()))
                .orElseThrow(() -> notFound(id));
    }

    private static ResourceNotFoundException notFound(UUID id) {
        return new ResourceNotFoundException("Order " + id + " was not found");
    }

    /** Either filter may be null, which means "do not filter on this". */
    public Page<Order> list(UUID merchantId, OrderStatus status, Pageable pageable) {
        List<Specification<Order>> filters = new ArrayList<>();
        if (merchantId != null) {
            filters.add((order, query, builder) -> builder.equal(order.get("merchantId"), merchantId));
        }
        if (!caller.isAdmin()) { // on top of any requested filter, only the caller's own orders
            UUID own = caller.merchantId();
            filters.add((order, query, builder) -> builder.equal(order.get("merchantId"), own));
        }
        if (status != null) {
            filters.add((order, query, builder) -> builder.equal(order.get("status"), status));
        }
        return repository.findAll(Specification.allOf(filters), pageable);
    }
}
