package com.careconnect.repo;

import com.careconnect.domain.StudentMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface StudentMappingRepository extends JpaRepository<StudentMapping, UUID> {
    Optional<StudentMapping> findByCaseId(UUID caseId);
}
