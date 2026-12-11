package com.careconnect.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Exact field/value set proposed to (and, once approved, authorised by) the student. */
@Entity @Table(name = "task_field_snapshots")
@Getter @Setter @NoArgsConstructor
public class TaskFieldSnapshot {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "task_id") private UUID taskId;
    private int version;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "approved_fields", columnDefinition = "jsonb")
    private Map<String, Object> approvedFields;
    @Column(name = "content_hash") private String contentHash;
    @CreationTimestamp @Column(name = "created_at", updatable = false) private Instant createdAt;
}
