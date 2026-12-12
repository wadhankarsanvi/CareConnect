package com.careconnect.repo;

import com.careconnect.domain.IdentityAccessRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface IdentityAccessRequestRepository extends JpaRepository<IdentityAccessRequest, UUID> {
    List<IdentityAccessRequest> findAllByOrderByCreatedAtDesc();
    List<IdentityAccessRequest> findByRequesterIdOrderByCreatedAtDesc(UUID requesterId);
    List<IdentityAccessRequest> findByCaseIdAndRequesterIdOrderByCreatedAtDesc(UUID caseId, UUID requesterId);
}
