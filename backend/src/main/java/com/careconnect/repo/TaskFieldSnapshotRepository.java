package com.careconnect.repo;

import com.careconnect.domain.TaskFieldSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface TaskFieldSnapshotRepository extends JpaRepository<TaskFieldSnapshot, UUID> {
    Optional<TaskFieldSnapshot> findByTaskIdAndVersion(UUID taskId, int version);
}
