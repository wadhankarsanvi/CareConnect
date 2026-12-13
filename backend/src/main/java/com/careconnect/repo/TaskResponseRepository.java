package com.careconnect.repo;

import com.careconnect.domain.TaskResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TaskResponseRepository extends JpaRepository<TaskResponse, UUID> {
    List<TaskResponse> findByRequest_IdInOrderByCreatedAtAsc(Collection<UUID> requestIds);
}
