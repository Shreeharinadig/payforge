package io.github.shreeharinadig.payforge.payment;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Finds payments that never reached a final state (UNKNOWN, or stuck in PROCESSING because the
 * app stopped) and asks the bank about them. It only asks; it never charges again.
 */
@Component
public class ReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationJob.class);

    private final PaymentRepository payments;
    private final PaymentProcessor processor;
    private final ReconciliationProperties properties;
    private final Clock clock;

    public ReconciliationJob(PaymentRepository payments, PaymentProcessor processor,
                             ReconciliationProperties properties, Clock clock) {
        this.payments = payments;
        this.processor = processor;
        this.properties = properties;
        this.clock = clock;
    }

    /** One run. Returns how many payments were checked. */
    public int run() {
        List<UUID> due = payments.findUnfinished(
                clock.instant().minus(properties.minAge()), properties.batchSize());
        for (UUID id : due) {
            try {
                processor.askBankAbout(id);
            } catch (RuntimeException ex) {
                // One bad payment must not stop the others.
                log.warn("Could not reconcile payment {}", id, ex);
            } finally {
                payments.markChecked(id, clock.instant());
            }
        }
        return due.size();
    }
}
