package com.careconnect.repo;

import com.careconnect.domain.SupportCase;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupportCaseRepository extends JpaRepository<SupportCase, UUID> {
    List<SupportCase> findByStudentIdOrderByCreatedAtDesc(UUID studentId);
    Optional<SupportCase> findByIdAndStudentId(UUID id, UUID studentId);
    List<SupportCase> findAllByOrderByCreatedAtDesc();
    boolean existsByCaseCode(String caseCode);
}
