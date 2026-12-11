package com.careconnect.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

/** Entity is ready; NotificationService + endpoints are part of the remaining work (see PROMPTS.md). */
@Entity @Table(name = "notifications")
@Getter @Setter @NoArgsConstructor
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "recipient_id") private UUID recipientId;
    private String type;
    @Column(name = "reference_id") private UUID referenceId;
    private String message;
    @Column(name = "read_at") private Instant readAt;
    @Column(name = "created_at") private Instant createdAt = Instant.now();
}
