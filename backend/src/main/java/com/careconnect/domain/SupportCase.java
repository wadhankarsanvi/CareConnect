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

@Entity @Table(name = "cases") @DynamicUpdate
@Getter @Setter @NoArgsConstructor
public class SupportCase {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "case_code") private String caseCode;
    @Column(name = "student_id") private UUID studentId;
    private String category;
    private String summary;
    @Column(name = "preferred_contact") private String preferredContact;
    @Enumerated(EnumType.STRING) private CaseStatus status = CaseStatus.OPEN;
    @CreationTimestamp @Column(name = "created_at", updatable = false) private Instant createdAt;
    @UpdateTimestamp @Column(name = "updated_at") private Instant updatedAt;
}
