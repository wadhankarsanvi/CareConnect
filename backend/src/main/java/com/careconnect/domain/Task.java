package com.careconnect.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "tasks") @DynamicUpdate
@Getter @Setter @NoArgsConstructor
public class Task {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "case_id")
    private SupportCase supportCase;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "department_id")
    private Department department;
    @Column(name = "task_type") private String taskType;
    private String purpose;
    @Enumerated(EnumType.STRING) private TaskStatus status = TaskStatus.AWAITING_CONSENT;
    @Column(name = "current_snapshot_version") private int currentSnapshotVersion = 1;
    /** Null unless a valid, non-withdrawn approval exists for that exact snapshot version. */
    @Column(name = "approved_snapshot_version") private Integer approvedSnapshotVersion;
    @Column(name = "admin_note") private String adminNote;
    @Column(name = "due_at") private Instant dueAt;
    @Column(name = "waiting_since") private Instant waitingSince;
    @Column(name = "paused_seconds", nullable = false) private long pausedSeconds;
    @Column(name = "created_by") private UUID createdBy;
    @Version private long version;
    @CreationTimestamp @Column(name = "created_at", updatable = false) private Instant createdAt;
    @UpdateTimestamp @Column(name = "updated_at") private Instant updatedAt;
}
