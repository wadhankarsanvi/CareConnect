package com.careconnect.repo;

import com.careconnect.domain.ConsentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ConsentRecordRepository extends JpaRepository<ConsentRecord, UUID> {
    Optional<ConsentRecord> findFirstByTaskIdOrderByDecidedAtDesc(UUID taskId);
}
