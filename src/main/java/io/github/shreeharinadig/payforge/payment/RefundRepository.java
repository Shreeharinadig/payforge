package io.github.shreeharinadig.payforge.payment;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefundRepository extends JpaRepository<Refund, UUID> {

    /** Refund progress is calculated from the refund records, not stored on the payment. */
    @Query("select coalesce(sum(r.amountMinor), 0L) from Refund r where r.payment.id = :paymentId")
    long totalRefunded(@Param("paymentId") UUID paymentId);

    /** The totals for a whole page of payments in one query, instead of one query per payment. */
    @Query("select new io.github.shreeharinadig.payforge.payment.RefundTotal(r.payment.id, sum(r.amountMinor)) "
            + "from Refund r where r.payment.id in :paymentIds group by r.payment.id")
    List<RefundTotal> totalsFor(@Param("paymentIds") Collection<UUID> paymentIds);
}