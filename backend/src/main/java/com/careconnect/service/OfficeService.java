package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.*;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.*;
import com.careconnect.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

/** Department staff side. Every read and write re-validates department + consent. */
@Service
public class OfficeService {
    private static final EnumSet<TaskStatus> VISIBLE = EnumSet.of(
            TaskStatus.OPEN, TaskStatus.IN_PROGRESS, TaskStatus.WAITING_ON_STUDENT, TaskStatus.DONE);
    private static final Map<TaskStatus, Set<TaskStatus>> TRANSITIONS = Map.of(
            TaskStatus.OPEN, Set.of(TaskStatus.IN_PROGRESS, TaskStatus.WAITING_ON_STUDENT, TaskStatus.DONE),
            TaskStatus.IN_PROGRESS, Set.of(TaskStatus.OPEN, TaskStatus.WAITING_ON_STUDENT, TaskStatus.DONE),
            TaskStatus.WAITING_ON_STUDENT, Set.of(TaskStatus.IN_PROGRESS, TaskStatus.DONE),
            TaskStatus.DONE, Set.of());

    private final TaskRepository tasks;
    private final TaskFieldSnapshotRepository snapshots;
    private final ConsentRecordRepository consents;
    private final CaseService caseService;
    private final AuditService audit;
    private final NotificationService notifications;

    public OfficeService(TaskRepository tasks, TaskFieldSnapshotRepository snapshots, ConsentRecordRepository consents,
                         CaseService caseService, AuditService audit, NotificationService notifications) {
        this.tasks = tasks; this.snapshots = snapshots; this.consents = consents;
        this.caseService = caseService; this.audit = audit; this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<OfficeTaskSummaryDto> list(AuthUser me) {
        UUID dept = requireDepartment(me);
        Instant now = Instant.now();
        return tasks.findByDepartmentIdAndStatusInAndApprovedSnapshotVersionIsNotNullOrderByCreatedAtDesc(dept, VISIBLE)
                .stream().filter(this::hasValidConsent).map(t -> {
                    Map<String, Object> f = approvedFields(t);
                    String ref = f.containsKey("caseCode") ? String.valueOf(f.get("caseCode"))
                            : "TASK-" + t.getId().toString().substring(0, 8).toUpperCase();
                    boolean overdue = t.getDueAt() != null && t.getDueAt().isBefore(now)
                            && t.getStatus() != TaskStatus.DONE
                            && t.getStatus() != TaskStatus.WAITING_ON_STUDENT;
                    return new OfficeTaskSummaryDto(t.getId(), ref, t.getTaskType(), t.getPurpose(),
                            t.getStatus().name(), t.getDueAt(), overdue);
                }).toList();
    }

    @Transactional(noRollbackFor = ApiException.class)
    public OfficeTaskDetailDto get(AuthUser me, UUID taskId) {
        Task t = authorisedTask(me, taskId);
        audit.log(me.id(), "TASK_VIEWED", "TASK", t.getId(), Map.of("version", t.getApprovedSnapshotVersion()));
        return detail(t);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public OfficeTaskDetailDto updateStatus(AuthUser me, UUID taskId, UpdateStatusRequest req) {
        Task t = authorisedTask(me, taskId);
        TaskStatus target = TaskStatus.valueOf(req.status());
        if (target != t.getStatus() && !TRANSITIONS.getOrDefault(t.getStatus(), Set.of()).contains(target))
            throw ApiException.badRequest("Cannot move task from " + t.getStatus() + " to " + target);
        TaskStatus from = t.getStatus();
        t.setStatus(target);
        if (req.note() != null && !req.note().isBlank()) t.setAdminNote(req.note().trim());
        tasks.saveAndFlush(t);   // @Version guards against a concurrent withdrawal
        audit.log(me.id(), "TASK_STATUS_CHANGED", "TASK", t.getId(), Map.of("from", from.name(), "to", target.name()));
        if (from != TaskStatus.DONE && target == TaskStatus.DONE) {
            notifications.notify(t.getSupportCase().getStudentId(), "TASK_COMPLETED", t.getId(),
                    "A support task for case " + t.getSupportCase().getCaseCode() + " has been completed");
        }
        caseService.recomputeStatus(t.getSupportCase());
        return detail(t);
    }

    /** Concealed 404 for anything outside the caller's department or without valid consent. */
    private Task authorisedTask(AuthUser me, UUID taskId) {
        UUID dept = requireDepartment(me);
        Task t = tasks.findById(taskId).orElseThrow(() -> ApiException.notFound("Task not found"));
        if (!t.getDepartment().getId().equals(dept) || !VISIBLE.contains(t.getStatus()) || !hasValidConsent(t)) {
            audit.log(me.id(), "TASK_ACCESS_DENIED", "TASK", taskId, Map.of());
            throw ApiException.notFound("Task not found");
        }
        return t;
    }

    private boolean hasValidConsent(Task t) {
        Integer v = t.getApprovedSnapshotVersion();
        if (v == null) return false;
        return consents.findFirstByTaskIdOrderByDecidedAtDesc(t.getId())
                .map(c -> c.getDecision() == ConsentDecision.APPROVE && c.getVersion() == v)
                .orElse(false);
    }

    private Map<String, Object> approvedFields(Task t) {
        return snapshots.findByTaskIdAndVersion(t.getId(), t.getApprovedSnapshotVersion())
                .map(TaskFieldSnapshot::getApprovedFields).orElse(Map.of());
    }

    private OfficeTaskDetailDto detail(Task t) {
        return new OfficeTaskDetailDto(t.getId(), t.getTaskType(), t.getPurpose(), t.getStatus().name(), t.getDueAt(),
                t.getAdminNote(), t.getApprovedSnapshotVersion(), approvedFields(t));
    }

    private UUID requireDepartment(AuthUser me) {
        if (me.departmentId() == null) throw new org.springframework.security.access.AccessDeniedException("No department");
        return me.departmentId();
    }
}
