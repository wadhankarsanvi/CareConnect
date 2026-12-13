package com.careconnect.repo;

import com.careconnect.domain.TaskRequest;
import com.careconnect.domain.TaskRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.LockModeType;

public interface TaskRequestRepository extends JpaRepository<TaskRequest, UUID> {
    List<TaskRequest> findByTask_IdOrderByCreatedAtAsc(UUID taskId);
    long countByTask_IdAndStatus(UUID taskId, TaskRequestStatus status);
    @Query("select r from TaskRequest r where r.task.supportCase.studentId = :studentId order by r.createdAt desc")
    List<TaskRequest> findByStudentId(@Param("studentId") UUID studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Task t where t.id = :taskId")
    java.util.Optional<com.careconnect.domain.Task> lockTask(@Param("taskId") UUID taskId);

    @Modifying
    @Query("update TaskRequest r set r.status = :expired "
         + "where r.status = :pending and r.expiresAt <= :now")
    int expirePending(@Param("now") Instant now,
                      @Param("expired") TaskRequestStatus expired,
                      @Param("pending") TaskRequestStatus pending);
}
