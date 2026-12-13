package com.careconnect.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity @Table(name = "task_requests")
@Getter @Setter @NoArgsConstructor
public class TaskRequest {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "task_id")
    private Task task;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private TaskRequestType type;
    @Column(nullable = false, length = 500) private String body;
    @Column(name = "office_location", length = 120) private String officeLocation;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "proposed_slots", columnDefinition = "jsonb")
    private List<Instant> proposedSlots;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private TaskRequestStatus status = TaskRequestStatus.PENDING;
    @Column(name = "created_by", nullable = false) private UUID createdBy;
    @CreationTimestamp @Column(name = "created_at", updatable = false) private Instant createdAt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
}
