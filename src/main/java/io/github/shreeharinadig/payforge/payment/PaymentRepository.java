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

    /** Ids of old unfinished payments that are due for a check, longest waiting first. */
    @Query(value = """
            SELECT id FROM payment
            WHERE status IN ('PROCESSING', 'UNKNOWN') AND NOT needs_review
              AND created_at < :createdBefore
              AND (next_check_at IS NULL OR next_check_at <= :now)
            ORDER BY next_check_at NULLS FIRST, created_at
            LIMIT :batchSize
            """, nativeQuery = true)
    List<UUID> findUnfinished(@Param("createdBefore") Instant createdBefore,
                              @Param("now") Instant now,
                              @Param("batchSize") int batchSize);

    /**
     * Notes one check of a payment that is still unfinished: the next one is due after a wait that
     * doubles each time, and after the last attempt the payment is marked for review. A direct
     * update, because checking a payment is not a change to it.
     */
    @Transactional
    @Modifying
    @Query(value = """
            UPDATE payment SET
                last_checked_at = :at,
                next_check_at = CAST(:at AS timestamptz)
                    + LEAST(:baseSeconds * power(2, check_attempts), :maxSeconds) * interval '1 second',
                check_attempts = check_attempts + 1,
                needs_review = check_attempts + 1 >= :maxAttempts
            WHERE id = :id AND status IN ('PROCESSING', 'UNKNOWN')
            """, nativeQuery = true)
    void markChecked(@Param("id") UUID id, @Param("at") Instant at,
                     @Param("baseSeconds") long baseSeconds, @Param("maxSeconds") long maxSeconds,
                     @Param("maxAttempts") int maxAttempts);

    @Query(value = "SELECT needs_review FROM payment WHERE id = :id", nativeQuery = true)
    boolean needsReview(@Param("id") UUID id);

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
