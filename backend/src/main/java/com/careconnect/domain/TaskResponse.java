package com.careconnect.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "task_responses")
@Getter @Setter @NoArgsConstructor
public class TaskResponse {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "request_id")
    private TaskRequest request;
    @Column(name = "student_id", nullable = false) private UUID studentId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private TaskResponseKind kind;
    @Column(length = 500) private String body;
    @Column(name = "chosen_slot") private Instant chosenSlot;
    @CreationTimestamp @Column(name = "created_at", updatable = false) private Instant createdAt;
}
