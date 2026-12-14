package io.github.shreeharinadig.payforge.common.audit;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** Turns auditing on. */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "auditClock")
public class AuditingConfig {

    /** PostgreSQL keeps microseconds, so we cut there too. */
    @Bean
    DateTimeProvider auditClock() {
        return () -> Optional.of(Instant.now().truncatedTo(ChronoUnit.MICROS));
    }
}
