package com.careconnect.repo;

import com.careconnect.domain.Task;
import com.careconnect.domain.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    List<Task> findBySupportCaseIdOrderByCreatedAtAsc(UUID caseId);

    @Query("select t from Task t where t.supportCase.studentId = :studentId and t.status = :status order by t.createdAt")
    List<Task> findForStudentByStatus(@Param("studentId") UUID studentId, @Param("status") TaskStatus status);

    List<Task> findByDepartmentIdAndStatusInAndApprovedSnapshotVersionIsNotNullOrderByCreatedAtDesc(
            UUID departmentId, Collection<TaskStatus> statuses);

    List<Task> findByDueAtBeforeAndStatusIn(Instant before, Collection<TaskStatus> statuses);

    List<Task> findByDepartmentIdIn(Collection<UUID> departmentIds);

    List<Task> findByDepartmentIdInAndDueAtBeforeAndStatusIn(
            Collection<UUID> departmentIds, Instant before, Collection<TaskStatus> statuses);
}
