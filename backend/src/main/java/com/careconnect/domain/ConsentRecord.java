package com.careconnect.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

/** Append-only. Never update or delete rows of this table. */
@Entity @Table(name = "consent_records")
@Getter @Setter @NoArgsConstructor
public class ConsentRecord {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "task_id", updatable = false) private UUID taskId;
    @Column(name = "student_id", updatable = false) private UUID studentId;
    @Enumerated(EnumType.STRING) @Column(updatable = false) private ConsentDecision decision;
    @Column(updatable = false) private int version;
    @Column(updatable = false) private String purpose;
    @Column(name = "decided_at", updatable = false) private Instant decidedAt = Instant.now();
}
