package io.github.shreeharinadig.payforge.common.audit;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Shared by entities whose rows change. Spring Data fills {@code updatedAt} on every insert and
 * update, so no service has to remember to do it.
 *
 * <p>There is no "updated by" yet: that needs login.
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class Auditable {

    @LastModifiedDate
    @Column(name = "updated_at")
    private Instant updatedAt;

    public Instant updatedAt() {
        return updatedAt;
    }
}
