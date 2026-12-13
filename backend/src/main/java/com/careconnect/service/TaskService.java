package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.*;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.*;
import com.careconnect.security.AuthUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Coordinator side: splitting a case into department tasks with explicit field snapshots. */
@Service
public class TaskService {
    /** Allowlist of shareable fields. Anything else is rejected (also used to validate AI output later). */
    public static final Set<String> ALLOWED_FIELDS = Set.of(
            "caseCode", "category", "issueSummary", "preferredContact",
            "semester", "feeTerm", "courseCode", "accommodationBlock");

    private final SupportCaseRepository cases;
    private final TaskRepository tasks;
    private final DepartmentRepository departments;
    private final TaskFieldSnapshotRepository snapshots;
    private final CaseService caseService;
    private final AuditService audit;
    private final NotificationService notifications;
    private final ObjectMapper json;

    public TaskService(SupportCaseRepository cases, TaskRepository tasks, DepartmentRepository departments,
                       TaskFieldSnapshotRepository snapshots, CaseService caseService, AuditService audit,
                       NotificationService notifications, ObjectMapper json) {
        this.cases = cases; this.tasks = tasks; this.departments = departments; this.snapshots = snapshots;
        this.caseService = caseService; this.audit = audit; this.notifications = notifications; this.json = json;
    }

    @Transactional(readOnly = true)
    public List<DepartmentDto> listDepartments() {
        return departments.findByActiveTrueOrderByName().stream()
                .map(d -> new DepartmentDto(d.getId(), d.getCode(), d.getName())).toList();
    }

    @Transactional
    public List<TaskSummaryDto> createTasks(AuthUser me, UUID caseId, CreateTasksRequest req) {
        SupportCase c = cases.findById(caseId).orElseThrow(() -> ApiException.notFound("Case not found"));
        if (c.getStatus() == CaseStatus.RESOLVED) throw ApiException.badRequest("Case is already resolved");

        List<TaskSummaryDto> created = new ArrayList<>();
        for (CreateTaskRequest r : req.tasks()) {
            Department dept = departments.findByCodeAndActiveTrue(r.departmentCode())
                    .orElseThrow(() -> ApiException.badRequest("Unknown department: " + r.departmentCode()));
            Map<String, Object> values = buildFieldValues(c, r.requestedFields(), r.fieldValues());

            Task t = new Task();
            t.setSupportCase(c);
            t.setDepartment(dept);
            t.setTaskType(r.taskType().trim().toUpperCase().replace(' ', '_'));
            t.setPurpose(r.purpose().trim());
            t.setStatus(TaskStatus.AWAITING_CONSENT);   // not visible to the department yet
            t.setCurrentSnapshotVersion(1);
            t.setCreatedBy(me.id());
            t.setDueAt(Instant.now().plus(r.dueInDays() == null ? 5 : r.dueInDays(), ChronoUnit.DAYS));
            tasks.saveAndFlush(t);

            saveSnapshot(t.getId(), 1, values);
            audit.log(me.id(), "TASK_CREATED", "TASK", t.getId(),
                    Map.of("department", dept.getCode(), "fields", new ArrayList<>(values.keySet())));
            notifications.notify(c.getStudentId(), "CONSENT_REQUIRED", t.getId(),
                    "A department needs your approval to share information for case " + c.getCaseCode());
            created.add(Mapper.taskSummary(t));
        }
        caseService.recomputeStatus(c);
        return created;
    }

    @Transactional
    public TaskSummaryDto updateTaskFields(AuthUser me, UUID taskId, UpdateTaskFieldsRequest req) {
        Task t = tasks.findById(taskId).orElseThrow(() -> ApiException.notFound("Task not found"));
        if (EnumSet.of(TaskStatus.DONE, TaskStatus.DECLINED, TaskStatus.REVOKED).contains(t.getStatus())) {
            throw ApiException.badRequest("Cannot edit a " + t.getStatus().name().toLowerCase() + " task");
        }
        SupportCase c = t.getSupportCase();
        Map<String, Object> values = buildFieldValues(c, req.requestedFields(), req.fieldValues());
        String newHash = sha256(values);
        String newPurpose = notBlank(req.purpose()) ? req.purpose().trim() : t.getPurpose();

        TaskFieldSnapshot current = snapshots.findByTaskIdAndVersion(t.getId(), t.getCurrentSnapshotVersion()).orElse(null);
        if (current != null && newHash.equals(current.getContentHash()) && newPurpose.equals(t.getPurpose())) {
            return Mapper.taskSummary(t);
        }

        int fromVersion = t.getCurrentSnapshotVersion();
        int newVersion = fromVersion + 1;
        saveSnapshot(t.getId(), newVersion, values);
        t.setPurpose(newPurpose);
        t.setCurrentSnapshotVersion(newVersion);
        t.setApprovedSnapshotVersion(null);
        t.setStatus(TaskStatus.AWAITING_CONSENT);
        tasks.saveAndFlush(t);

        audit.log(me.id(), "TASK_FIELDS_CHANGED", "TASK", t.getId(),
                Map.of("fromVersion", fromVersion, "toVersion", newVersion));
        notifications.notify(c.getStudentId(), "CONSENT_REQUIRED", t.getId(),
                "A department needs your approval to share information for case " + c.getCaseCode());
        caseService.recomputeStatus(c);
        return Mapper.taskSummary(t);
    }

    @Transactional
    public void requestAdditionalFields(AuthUser me, Task t, List<String> requestedFields,
                                        Map<String, String> requestedValues) {
        if (requestedFields == null || requestedFields.isEmpty())
            throw ApiException.badRequest("At least one field must be requested");
        TaskFieldSnapshot current = snapshots.findByTaskIdAndVersion(t.getId(), t.getApprovedSnapshotVersion())
                .orElseThrow(() -> ApiException.notFound("Task not found"));
        LinkedHashSet<String> fields = new LinkedHashSet<>(current.getApprovedFields().keySet());
        fields.addAll(requestedFields);
        Map<String, String> values = new HashMap<>();
        current.getApprovedFields().forEach((key, value) -> values.put(key, String.valueOf(value)));
        if (requestedValues != null) values.putAll(requestedValues);

        Map<String, Object> next = buildFieldValues(t.getSupportCase(), new ArrayList<>(fields), values);
        int fromVersion = t.getCurrentSnapshotVersion();
        int newVersion = fromVersion + 1;
        saveSnapshot(t.getId(), newVersion, next);
        t.setCurrentSnapshotVersion(newVersion);
        t.setApprovedSnapshotVersion(null);
        t.setStatus(TaskStatus.AWAITING_CONSENT);
        tasks.saveAndFlush(t);

        audit.log(me.id(), "TASK_FIELDS_CHANGED", "TASK", t.getId(),
                Map.of("fromVersion", fromVersion, "toVersion", newVersion));
        notifications.notify(t.getSupportCase().getStudentId(), "CONSENT_REQUIRED",
                t.getId(), "A department needs your approval to share information for case "
                        + t.getSupportCase().getCaseCode());
    }

    Map<String, Object> buildFieldValues(SupportCase c, List<String> requestedFields, Map<String, String> fieldValues) {
        Map<String, String> extra = fieldValues == null ? Map.of() : fieldValues;
        Map<String, Object> values = new LinkedHashMap<>();
        for (String f : new LinkedHashSet<>(requestedFields)) {
            if (!ALLOWED_FIELDS.contains(f)) throw ApiException.badRequest("Field not shareable: " + f);
            Object v = switch (f) {
                case "caseCode" -> c.getCaseCode();
                case "category" -> c.getCategory();
                case "preferredContact" -> c.getPreferredContact();
                case "issueSummary" -> notBlank(extra.get(f)) ? extra.get(f).trim() : c.getSummary();
                default -> {
                    if (!notBlank(extra.get(f))) throw ApiException.badRequest("A value is required for field: " + f);
                    yield extra.get(f).trim();
                }
            };
            values.put(f, v);
        }
        if (values.isEmpty()) throw ApiException.badRequest("At least one field must be requested");
        return values;
    }

    TaskFieldSnapshot saveSnapshot(UUID taskId, int version, Map<String, Object> values) {
        TaskFieldSnapshot s = new TaskFieldSnapshot();
        s.setTaskId(taskId);
        s.setVersion(version);
        s.setApprovedFields(values);
        s.setContentHash(sha256(values));
        return snapshots.save(s);
    }

    private String sha256(Map<String, Object> values) {
        try {
            byte[] bytes = json.writeValueAsString(new TreeMap<>(values)).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception e) {
            throw new IllegalStateException("Could not hash snapshot", e);
        }
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }

}
