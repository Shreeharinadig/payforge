package io.github.shreeharinadig.payforge.payment;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface PaymentRepository extends JpaRepository<Payment, UUID>, JpaSpecificationExecutor<Payment> {

    /** Locks the payment's row until the transaction ends. Refunds use it (rule R3). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findWithLockById(UUID id);

    /** Ids of old unfinished payments, least recently checked first. */
    @Query(value = """
            SELECT id FROM payment
            WHERE status IN ('PROCESSING', 'UNKNOWN') AND created_at < :createdBefore
            ORDER BY last_checked_at NULLS FIRST, created_at
            LIMIT :batchSize
            """, nativeQuery = true)
    List<UUID> findUnfinished(@Param("createdBefore") Instant createdBefore,
                              @Param("batchSize") int batchSize);

    /** A direct update: checking a payment is not a change to it. */
    @Transactional
    @Modifying
    @Query(value = "UPDATE payment SET last_checked_at = :at WHERE id = :id", nativeQuery = true)
    void markChecked(@Param("id") UUID id, @Param("at") Instant at);

    boolean existsByOrderIdAndStatusIn(UUID orderId, Collection<PaymentStatus> statuses);

    /**
     * The N+1 fix. The response of every payment shows its merchant, and the merchant is found
     * through the order. The entity graph says "load the order in the same query, with a join".
     * Without it, a page of 20 payments is 1 query for the payments plus 20 for their orders.
     */
    @Override
    @EntityGraph(attributePaths = "order")
    Page<Payment> findAll(Specification<Payment> spec, Pageable pageable);
}
