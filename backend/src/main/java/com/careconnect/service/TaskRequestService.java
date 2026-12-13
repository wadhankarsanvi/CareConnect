package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.*;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.*;
import com.careconnect.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class TaskRequestService {
    private static final Pattern CONTACT_DETAILS = Pattern.compile(
            "(?i)([A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,})|(?<!\\d)\\+?\\d[\\d\\s().-]{7,}\\d(?!\\d)");

    private final TaskRepository tasks;
    private final TaskRequestRepository requests;
    private final TaskResponseRepository responses;
    private final TaskFieldSnapshotRepository snapshots;
    private final ConsentRecordRepository consents;
    private final UserRepository users;
    private final TaskService taskService;
    private final AuditService audit;
    private final NotificationService notifications;
    private final CaseService caseService;

    public TaskRequestService(TaskRepository tasks, TaskRequestRepository requests,
                              TaskResponseRepository responses, TaskFieldSnapshotRepository snapshots,
                              ConsentRecordRepository consents, UserRepository users, TaskService taskService,
                              AuditService audit, NotificationService notifications, CaseService caseService) {
        this.tasks = tasks;
        this.requests = requests;
        this.responses = responses;
        this.snapshots = snapshots;
        this.consents = consents;
        this.users = users;
        this.taskService = taskService;
        this.audit = audit;
        this.notifications = notifications;
        this.caseService = caseService;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public TaskRequestDto create(AuthUser me, UUID taskId, CreateOfficeRequest req) {
        Task task = requests.lockTask(taskId).orElse(null);
        if (!authorisedStaff(me, task, taskId)) throw ApiException.notFound("Task not found");
        validateActiveTask(task);
        validateRequest(req);

        if (requests.countByTask_IdAndStatus(taskId, TaskRequestStatus.PENDING) >= 5)
            throw ApiException.badRequest("A task can have at most five pending requests");

        if (req.type().equals("FIELD_REQUEST")) validateFieldRequest(task, req);

        TaskRequest request = new TaskRequest();
        request.setTask(task);
        request.setType(TaskRequestType.valueOf(req.type()));
        request.setBody(req.body().trim());
        request.setOfficeLocation(blankToNull(req.officeLocation()));
        request.setProposedSlots(req.proposedSlots() == null ? List.of() : req.proposedSlots());
        request.setCreatedBy(me.id());
        request.setExpiresAt(Instant.now().plus(req.expiresInDays() == null ? 7 : req.expiresInDays(), ChronoUnit.DAYS));
        request = requests.saveAndFlush(request);

        if (request.getType() == TaskRequestType.FIELD_REQUEST) {
            taskService.requestAdditionalFields(me, task, req.requestedFields(), req.fieldValues());
        } else {
            task.setStatus(TaskStatus.WAITING_ON_STUDENT);
        }

        audit.log(me.id(), "TASK_REQUEST_CREATED", "TASK_REQUEST", request.getId(),
                Map.of("type", request.getType().name(), "status", request.getStatus().name()));
        notifications.notify(task.getSupportCase().getStudentId(), "REQUEST_RECEIVED", task.getId(),
                "Your " + task.getDepartment().getName() + " has a request for you on case "
                        + task.getSupportCase().getCaseCode());
        return toDto(request, List.of());
    }

    @Transactional(noRollbackFor = ApiException.class)
    public List<TaskRequestDto> staffThread(AuthUser me, UUID taskId) {
        Task task = tasks.findById(taskId).orElse(null);
        if (!authorisedStaff(me, task, taskId)) throw ApiException.notFound("Task not found");
        List<TaskRequest> thread = requests.findByTask_IdOrderByCreatedAtAsc(taskId);
        return withResponses(thread);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public List<TaskRequestDto> studentThread(AuthUser me, UUID taskId) {
        Task task = tasks.findById(taskId).orElse(null);
        if (task == null || !task.getSupportCase().getStudentId().equals(me.id())) {
            audit.log(me.id(), "TASK_REQUEST_ACCESS_DENIED", "TASK", taskId, Map.of());
            throw ApiException.notFound("Task not found");
        }
        return withResponses(requests.findByTask_IdOrderByCreatedAtAsc(taskId));
    }

    @Transactional(readOnly = true)
    public List<TaskRequestDto> studentRequests(AuthUser me) {
        return withResponses(requests.findByStudentId(me.id()));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public List<TaskRequestMetadataDto> coordinatorMetadata(AuthUser me, UUID taskId) {
        Task task = tasks.findById(taskId).orElse(null);
        if (task == null || me.role() != Role.COORDINATOR) {
            audit.log(me.id(), "TASK_REQUEST_ACCESS_DENIED", "TASK", taskId, Map.of());
            throw ApiException.notFound("Task not found");
        }
        return requests.findByTask_IdOrderByCreatedAtAsc(taskId).stream()
                .map(r -> new TaskRequestMetadataDto(r.getId(), r.getType().name(), r.getStatus().name(),
                        r.getCreatedAt(), r.getExpiresAt()))
                .toList();
    }

    @Transactional(noRollbackFor = ApiException.class)
    public TaskResponseDto respond(AuthUser me, UUID requestId, RespondToRequestRequest req) {
        TaskRequest request = requests.findById(requestId).orElse(null);
        if (request == null || !request.getTask().getSupportCase().getStudentId().equals(me.id())) {
            audit.log(me.id(), "TASK_REQUEST_ACCESS_DENIED", "TASK_REQUEST", requestId, Map.of());
            throw ApiException.notFound("Request not found");
        }
        Task task = request.getTask();
        if (request.getStatus() != TaskRequestStatus.PENDING)
            throw ApiException.badRequest("This request is no longer open");
        if (!request.getExpiresAt().isAfter(Instant.now()))
            throw ApiException.badRequest("This request has expired");
        if (EnumSet.of(TaskStatus.REVOKED, TaskStatus.DECLINED).contains(task.getStatus()))
            throw ApiException.badRequest("This task no longer accepts responses");
        TaskResponseKind kind = TaskResponseKind.valueOf(req.kind());
        validateResponse(request, kind, req);

        TaskResponse response = new TaskResponse();
        response.setRequest(request);
        response.setStudentId(me.id());
        response.setKind(kind);
        response.setBody(blankToNull(req.body()));
        response.setChosenSlot(req.chosenSlot());
        response = responses.saveAndFlush(response);

        audit.log(me.id(), "TASK_REQUEST_ANSWERED", "TASK_REQUEST", requestId,
                Map.of("type", request.getType().name(), "kind", kind.name()));
        notifyStaff(task, "REQUEST_ANSWERED", "A student has responded to a request on a department task");
        return toDto(response);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public TaskRequestDto setOutcome(AuthUser me, UUID taskId, TaskOutcomeRequest req) {
        Task task = requests.lockTask(taskId).orElse(null);
        if (!authorisedStaff(me, task, taskId)) throw ApiException.notFound("Task not found");
        validateActiveTask(task);
        validateNoPersonalContact(req.note());
        if (EnumSet.of(TaskStatus.DONE, TaskStatus.DECLINED, TaskStatus.REVOKED,
                TaskStatus.AWAITING_CONSENT).contains(task.getStatus()))
            throw ApiException.badRequest("This task cannot receive an outcome");

        String outcomeText = req.outcome() + ": " + req.reasonTemplate()
                + (req.note() == null || req.note().isBlank() ? "" : " — " + req.note().trim());
        TaskRequest request = new TaskRequest();
        request.setTask(task);
        request.setType(TaskRequestType.OUTCOME);
        request.setBody(outcomeText);
        request.setStatus(TaskRequestStatus.ANSWERED);
        request.setCreatedBy(me.id());
        request.setExpiresAt(Instant.now());
        request = requests.saveAndFlush(request);

        TaskStatus from = task.getStatus();
        task.setStatus(TaskStatus.DONE);
        requests.findByTask_IdOrderByCreatedAtAsc(taskId).stream()
                .filter(pending -> pending.getStatus() == TaskRequestStatus.PENDING)
                .forEach(pending -> pending.setStatus(TaskRequestStatus.CANCELLED));
        audit.log(me.id(), "TASK_OUTCOME_SET", "TASK", task.getId(),
                Map.of("outcome", req.outcome(), "reasonTemplate", req.reasonTemplate()));
        audit.log(me.id(), "TASK_STATUS_CHANGED", "TASK", task.getId(),
                Map.of("from", from.name(), "to", TaskStatus.DONE.name()));
        notifications.notify(task.getSupportCase().getStudentId(), "TASK_COMPLETED", task.getId(),
                "A department has completed its work on your support task.");
        caseService.recomputeStatus(task.getSupportCase());
        return toDto(request, List.of());
    }

    @Transactional
    public int expireOverdue() {
        return requests.expirePending(Instant.now(), TaskRequestStatus.EXPIRED, TaskRequestStatus.PENDING);
    }

    private boolean authorisedStaff(AuthUser me, Task task, UUID taskId) {
        if (task == null || me.role() != Role.STAFF
                || !Objects.equals(task.getDepartment().getId(), me.departmentId())
                || task.getApprovedSnapshotVersion() == null
                || !hasValidConsent(task)
                || task.getStatus() == TaskStatus.REVOKED) {
            audit.log(me.id(), "TASK_REQUEST_ACCESS_DENIED", "TASK", taskId, Map.of());
            return false;
        }
        return true;
    }

    private void validateActiveTask(Task task) {
        if (!EnumSet.of(TaskStatus.OPEN, TaskStatus.IN_PROGRESS, TaskStatus.WAITING_ON_STUDENT)
                .contains(task.getStatus()))
            throw ApiException.badRequest("This task cannot receive a request");
    }

    private boolean hasValidConsent(Task task) {
        return consents.findFirstByTaskIdOrderByDecidedAtDesc(task.getId())
                .map(c -> c.getDecision() == ConsentDecision.APPROVE
                        && c.getVersion() == task.getApprovedSnapshotVersion())
                .orElse(false);
    }

    private void validateRequest(CreateOfficeRequest req) {
        validateNoPersonalContact(req.body());
        validateNoPersonalContact(req.officeLocation());
        List<Instant> slots = req.proposedSlots() == null ? List.of() : req.proposedSlots();
        if (slots.size() > 3 || new HashSet<>(slots).size() != slots.size())
            throw ApiException.badRequest("Choose up to three distinct appointment times");
        if (req.type().equals("VISIT_INVITE")) {
            if (slots.isEmpty()) throw ApiException.badRequest("A visit invitation needs at least one proposed time");
            if (slots.stream().anyMatch(slot -> !slot.isAfter(Instant.now())))
                throw ApiException.badRequest("Proposed visit times must be in the future");
        } else if (!slots.isEmpty()) {
            throw ApiException.badRequest("Proposed times are only available for visit invitations");
        }
        if (!req.type().equals("FIELD_REQUEST")
                && ((req.requestedFields() != null && !req.requestedFields().isEmpty())
                || (req.fieldValues() != null && !req.fieldValues().isEmpty())))
            throw ApiException.badRequest("Only field requests can include requested fields");
    }

    private void validateFieldRequest(Task task, CreateOfficeRequest req) {
        if (req.requestedFields() == null || req.requestedFields().isEmpty())
            throw ApiException.badRequest("Choose at least one field to request");
        if (!TaskService.ALLOWED_FIELDS.containsAll(req.requestedFields()))
            throw ApiException.badRequest("A requested field is not shareable");
        TaskFieldSnapshot current = snapshots.findByTaskIdAndVersion(task.getId(), task.getApprovedSnapshotVersion())
                .orElseThrow(() -> ApiException.notFound("Task not found"));
        LinkedHashSet<String> fields = new LinkedHashSet<>(current.getApprovedFields().keySet());
        fields.addAll(req.requestedFields());
        Map<String, String> values = new HashMap<>();
        current.getApprovedFields().forEach((key, value) -> values.put(key, String.valueOf(value)));
        if (req.fieldValues() != null) values.putAll(req.fieldValues());
        taskService.buildFieldValues(task.getSupportCase(), new ArrayList<>(fields), values);
    }

    private void validateResponse(TaskRequest request, TaskResponseKind kind, RespondToRequestRequest req) {
        validateNoPersonalContact(req.body());
        if (kind == TaskResponseKind.REPLY && (req.body() == null || req.body().isBlank()))
            throw ApiException.badRequest("A reply message is required");
        if (kind == TaskResponseKind.SLOT_CHOSEN) {
            if (req.chosenSlot() == null || request.getProposedSlots() == null
                    || !request.getProposedSlots().contains(req.chosenSlot()))
                throw ApiException.badRequest("Choose one of the proposed appointment times");
        } else if (req.chosenSlot() != null) {
            throw ApiException.badRequest("A chosen time is only valid for a slot selection");
        }
        if (kind == TaskResponseKind.SLOT_DECLINED && request.getType() != TaskRequestType.VISIT_INVITE)
            throw ApiException.badRequest("This request does not contain appointment times");
    }

    private void notifyStaff(Task task, String type, String message) {
        users.findByRoleAndDepartmentIdAndActiveTrue(Role.STAFF, task.getDepartment().getId())
                .forEach(staff -> notifications.notify(staff.getId(), type, task.getId(), message));
    }

    private List<TaskRequestDto> withResponses(List<TaskRequest> thread) {
        if (thread.isEmpty()) return List.of();
        Map<UUID, List<TaskResponseDto>> byRequest = responses.findByRequest_IdInOrderByCreatedAtAsc(
                        thread.stream().map(TaskRequest::getId).toList()).stream()
                .collect(Collectors.groupingBy(response -> response.getRequest().getId(),
                        Collectors.mapping(this::toDto, Collectors.toList())));
        return thread.stream().map(r -> toDto(r, byRequest.getOrDefault(r.getId(), List.of()))).toList();
    }

    private TaskRequestDto toDto(TaskRequest request, List<TaskResponseDto> answers) {
        Task task = request.getTask();
        return new TaskRequestDto(request.getId(), task.getId(), task.getSupportCase().getId(),
                task.getSupportCase().getCaseCode(),
                task.getDepartment().getName(), request.getType().name(), request.getBody(),
                request.getOfficeLocation(), request.getProposedSlots(), request.getStatus().name(),
                request.getCreatedAt(), request.getExpiresAt(), answers);
    }

    private TaskResponseDto toDto(TaskResponse response) {
        return new TaskResponseDto(response.getId(), response.getKind().name(), response.getBody(),
                response.getChosenSlot(), response.getCreatedAt());
    }

    private void validateNoPersonalContact(String text) {
        if (text != null && CONTACT_DETAILS.matcher(text).find())
            throw ApiException.badRequest("Keep personal contact details out of messages.");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
