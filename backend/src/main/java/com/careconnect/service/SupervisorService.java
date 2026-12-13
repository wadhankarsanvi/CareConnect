package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.*;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.*;
import com.careconnect.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Metadata-only oversight scoped to the supervisor's assigned departments. Never exposes snapshot field values. */
@Service
public class SupervisorService {
    private static final EnumSet<TaskStatus> ACTIVE =
            EnumSet.of(TaskStatus.AWAITING_CONSENT, TaskStatus.OPEN, TaskStatus.IN_PROGRESS,
                    TaskStatus.WAITING_ON_STUDENT);

    private final TaskRepository tasks;
    private final SupervisorDepartmentRepository supervisorDepartments;
    private final UserRepository users;
    private final AuditService audit;
    private final NotificationService notifications;
    private final AiClient ai;

    public SupervisorService(TaskRepository tasks, SupervisorDepartmentRepository supervisorDepartments,
                             UserRepository users, AuditService audit, NotificationService notifications,
                             AiClient ai) {
        this.tasks = tasks;
        this.supervisorDepartments = supervisorDepartments;
        this.users = users;
        this.audit = audit;
        this.notifications = notifications;
        this.ai = ai;
    }

    @Transactional(readOnly = true)
    public SupervisorOverviewDto overview(AuthUser me) {
        Set<UUID> deptIds = assignedDepartments(me.id());
        if (deptIds.isEmpty()) {
            return new SupervisorOverviewDto(Map.of(), Map.of(), List.of(), 0L, 0L);
        }

        List<Task> scoped = tasks.findByDepartmentIdIn(deptIds);
        Map<String, Long> byStatus = new TreeMap<>();
        Map<String, Map<String, Long>> byDept = new TreeMap<>();
        Set<UUID> caseIds = new HashSet<>();
        for (Task t : scoped) {
            caseIds.add(t.getSupportCase().getId());
            byStatus.merge(t.getStatus().name(), 1L, Long::sum);
            byDept.computeIfAbsent(t.getDepartment().getName(), k -> new TreeMap<>())
                    .merge(t.getStatus().name(), 1L, Long::sum);
        }

        Instant now = Instant.now();
        List<OverdueTaskDto> overdue = tasks
                .findByDepartmentIdInAndDueAtBeforeAndStatusIn(deptIds, now, ACTIVE).stream()
                .filter(t -> t.getStatus() != TaskStatus.WAITING_ON_STUDENT)
                .sorted(Comparator.comparing(Task::getDueAt))
                .map(t -> new OverdueTaskDto(t.getId(), t.getDepartment().getName(), t.getTaskType(),
                        t.getStatus().name(), t.getDueAt(), Duration.between(t.getDueAt(), now).toDays()))
                .toList();
        return new SupervisorOverviewDto(byStatus, byDept, overdue, caseIds.size(),
                byStatus.getOrDefault(TaskStatus.WAITING_ON_STUDENT.name(), 0L));
    }

    @Transactional
    public void escalate(AuthUser me, UUID taskId, EscalateTaskRequest req) {
        Set<UUID> deptIds = assignedDepartments(me.id());
        Task t = tasks.findById(taskId).orElseThrow(() -> ApiException.notFound("Task not found"));
        if (!deptIds.contains(t.getDepartment().getId())) {
            throw ApiException.notFound("Task not found");
        }
        audit.log(me.id(), "TASK_ESCALATED", "TASK", t.getId(),
                Map.of("department", t.getDepartment().getCode()));
        String msg = "An overdue " + t.getTaskType() + " task has been escalated by a supervisor";
        users.findByRoleAndDepartmentIdAndActiveTrue(Role.STAFF, t.getDepartment().getId())
                .forEach(staff -> notifications.notify(staff.getId(), "TASK_ESCALATED", t.getId(), msg));
    }

    @Transactional
    public AiSupervisorReportResponse aiReport(AuthUser me) {
        SupervisorOverviewDto ov = overview(me);
        String systemPrompt = "You are a university student-support operations supervisor assistant. "
                + "Write a concise plain-English status report summarizing workload, bottlenecks, and 2-3 suggested follow-ups "
                + "based strictly on the aggregate counts below.";
        String userPrompt = "Total cases: " + ov.totalCases()
                + "\nCounts by status: " + ov.byStatus()
                + "\nCounts by department: " + ov.byDepartment()
                + "\nOverdue count: " + ov.overdue().size()
                + "\nOverdue departments: " + ov.overdue().stream()
                        .map(o -> o.departmentName() + " (" + o.taskType() + ", " + o.daysOverdue() + "d overdue)")
                        .toList();

        String report = ai.chat(systemPrompt, userPrompt, false);
        audit.log(me.id(), "AI_SUPERVISOR_REPORT_GENERATED", "SUPERVISOR_OVERVIEW", me.id(),
                Map.of("totalCases", ov.totalCases(), "overdueCount", ov.overdue().size()));
        return new AiSupervisorReportResponse(report);
    }

    private Set<UUID> assignedDepartments(UUID supervisorId) {
        return supervisorDepartments.findBySupervisorId(supervisorId).stream()
                .map(SupervisorDepartment::getDepartmentId)
                .collect(java.util.stream.Collectors.toSet());
    }
}
