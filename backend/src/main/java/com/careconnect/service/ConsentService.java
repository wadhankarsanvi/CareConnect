package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.*;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.*;
import com.careconnect.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Student side: per-task consent with exact snapshot versioning. */
@Service
public class ConsentService {
    private final TaskRepository tasks;
    private final TaskFieldSnapshotRepository snapshots;
    private final ConsentRecordRepository consents;
    private final UserRepository users;
    private final CaseService caseService;
    private final AuditService audit;
    private final NotificationService notifications;

    public ConsentService(TaskRepository tasks, TaskFieldSnapshotRepository snapshots,
                          ConsentRecordRepository consents, UserRepository users,
                          CaseService caseService, AuditService audit, NotificationService notifications) {
        this.tasks = tasks; this.snapshots = snapshots; this.consents = consents; this.users = users;
        this.caseService = caseService; this.audit = audit; this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<ConsentPreviewDto> pending(AuthUser me) {
        return tasks.findForStudentByStatus(me.id(), TaskStatus.AWAITING_CONSENT).stream().map(t -> {
            var snap = snapshots.findByTaskIdAndVersion(t.getId(), t.getCurrentSnapshotVersion())
                    .orElseThrow(() -> new IllegalStateException("Missing snapshot for task " + t.getId()));
            return new ConsentPreviewDto(t.getId(), t.getSupportCase().getCaseCode(), t.getDepartment().getName(),
                    t.getTaskType(), t.getPurpose(), snap.getVersion(), snap.getApprovedFields());
        }).toList();
    }

    @Transactional
    public TaskSummaryDto decide(AuthUser me, UUID taskId, ConsentDecisionRequest req) {
        Task t = ownedTask(me, taskId);
        if (t.getStatus() != TaskStatus.AWAITING_CONSENT)
            throw ApiException.badRequest("This task is not awaiting a decision");
        if (req.snapshotVersion() != t.getCurrentSnapshotVersion())
            throw ApiException.conflict("The sharing details changed. Please review the latest version.");

        ConsentDecision decision = ConsentDecision.valueOf(req.decision());
        record(me, t, decision, req.snapshotVersion());
        if (decision == ConsentDecision.APPROVE) {
            t.setApprovedSnapshotVersion(req.snapshotVersion());
            t.setStatus(TaskStatus.OPEN);   // activated atomically with the consent record
            notifyDepartmentStaff(t, "TASK_ASSIGNED", "A new department task has been assigned to your queue");
        } else {
            t.setApprovedSnapshotVersion(null);
            t.setStatus(TaskStatus.DECLINED);
        }
        audit.log(me.id(), "CONSENT_" + decision.name(), "TASK", t.getId(), Map.of("version", req.snapshotVersion()));
        caseService.recomputeStatus(t.getSupportCase());
        return Mapper.taskSummary(t);
    }

    @Transactional
    public TaskSummaryDto withdraw(AuthUser me, UUID taskId) {
        Task t = ownedTask(me, taskId);
        if (!EnumSet.of(TaskStatus.OPEN, TaskStatus.IN_PROGRESS, TaskStatus.WAITING_ON_STUDENT,
                TaskStatus.DONE).contains(t.getStatus())
                || t.getApprovedSnapshotVersion() == null)
            throw ApiException.badRequest("There is no active consent to withdraw for this task");

        record(me, t, ConsentDecision.WITHDRAW, t.getApprovedSnapshotVersion());
        t.setApprovedSnapshotVersion(null);              // blocks every future read of the fields
        if (t.getStatus() != TaskStatus.DONE) t.setStatus(TaskStatus.REVOKED);  // DONE stays DONE for history
        tasks.saveAndFlush(t);
        audit.log(me.id(), "CONSENT_WITHDRAWN", "TASK", t.getId(), Map.of());
        notifyDepartmentStaff(t, "TASK_REVOKED", "Consent was withdrawn for a department task");
        caseService.recomputeStatus(t.getSupportCase());
        return Mapper.taskSummary(t);
    }

    private void notifyDepartmentStaff(Task t, String type, String message) {
        users.findByRoleAndDepartmentIdAndActiveTrue(Role.STAFF, t.getDepartment().getId())
                .forEach(staff -> notifications.notify(staff.getId(), type, t.getId(), message));
    }

    private Task ownedTask(AuthUser me, UUID taskId) {
        Task t = tasks.findById(taskId).orElseThrow(() -> ApiException.notFound("Task not found"));
        if (!t.getSupportCase().getStudentId().equals(me.id())) throw ApiException.notFound("Task not found");
        return t;
    }

    private void record(AuthUser me, Task t, ConsentDecision d, int version) {
        ConsentRecord r = new ConsentRecord();
        r.setTaskId(t.getId());
        r.setStudentId(me.id());
        r.setDecision(d);
        r.setVersion(version);
        r.setPurpose(t.getPurpose());
        consents.save(r);
    }
}
