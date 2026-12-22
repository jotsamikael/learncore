package com.dodibo.learncore.common;


import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * Common columns for domain entities: surrogate id, public uuid, soft-delete flag,
 * auditing and an optimistic-locking version.
 */
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {
    @Id
    @GeneratedValue
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private String uuid;

    private boolean isActivated;

    private boolean isDeleted;

    /**
     * Optimistic lock: concurrent updates of the same row fail with
     * ObjectOptimisticLockingFailureException instead of silently overwriting each other.
     */
    @Version
    private Long version;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @LastModifiedDate
    @Column(insertable = false)
    private LocalDateTime lastModifiedDate;

    /** Null when created without an authenticated user (seeders, self-registration). */
    @CreatedBy
    @Column(updatable = false)
    private Long createdBy;

    @LastModifiedBy
    private Long lastModifiedBy;

    // Each entity must declare its prefix e.g "us", "qs"
    protected abstract String uuidPrefix();

    @PrePersist
    private void generateUid() {
        if (this.uuid == null) {
            this.uuid = UuidGenerator.generate(uuidPrefix());
        }
    }
}
