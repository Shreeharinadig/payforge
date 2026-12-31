package io.github.shreeharinadig.payforge.payment;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** The timer for {@link ReconciliationJob}. Tests switch it off and run the job themselves. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "payforge.reconciliation.enabled", matchIfMissing = true)
class ReconciliationSchedule {

    private final ReconciliationJob job;

    ReconciliationSchedule(ReconciliationJob job) {
        this.job = job;
    }

    // fixedDelay: the next run starts only after the previous one has finished.
    @Scheduled(fixedDelayString = "${payforge.reconciliation.interval:1m}",
            initialDelayString = "${payforge.reconciliation.interval:1m}")
    void reconcile() {
        job.run();
    }
}
