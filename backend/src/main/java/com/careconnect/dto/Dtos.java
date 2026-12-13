package com.careconnect.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** All request/response DTOs. JPA entities are never returned directly. */
public final class Dtos {
    private Dtos() {}

    // ---- auth ----
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record UserDto(UUID id, String email, String fullName, String role,
                          UUID departmentId, String departmentCode, String departmentName) {}
    public record LoginResponse(String token, UserDto user) {}

    // ---- cases ----
    public record CreateCaseRequest(
            @NotBlank @Pattern(regexp = "ACADEMIC_SUPPORT|FINANCIAL|ACCOMMODATION|WELLBEING|DISABILITY|OTHER") String category,
            @NotBlank @Size(min = 10, max = 2000) String summary,
            @Pattern(regexp = "IN_APP|EMAIL|PHONE") String preferredContact) {}
    public record CaseCreatedResponse(UUID caseId, String caseCode, String status, Instant createdAt) {}
    public record CaseSummaryDto(UUID id, String caseCode, String category, String status,
                                 int taskCount, Instant createdAt) {}
    public record TaskSummaryDto(UUID id, String departmentCode, String departmentName, String taskType,
                                 String purpose, String status, Instant dueAt, boolean consentActive) {}
    public record CaseDetailDto(UUID id, String caseCode, String category, String summary, String preferredContact,
                                String status, Instant createdAt, List<TaskSummaryDto> tasks) {}

    // ---- coordinator ----
    public record DepartmentDto(UUID id, String code, String name) {}
    public record CreateTaskRequest(
            @NotBlank String departmentCode,
            @NotBlank @Size(max = 60) String taskType,
            @NotBlank @Size(max = 500) String purpose,
            @NotEmpty List<String> requestedFields,
            Map<String, String> fieldValues,
            @Min(1) @Max(60) Integer dueInDays) {}
    public record CreateTasksRequest(@NotEmpty List<@Valid CreateTaskRequest> tasks) {}
    public record UpdateTaskFieldsRequest(@Size(max = 500) String purpose,
                                        @NotEmpty List<String> requestedFields,
                                        Map<String, String> fieldValues) {}

    // ---- consent ----
    public record ConsentPreviewDto(UUID taskId, String caseCode, String departmentName, String taskType,
                                    String purpose, int snapshotVersion, Map<String, Object> fields) {}
    public record ConsentDecisionRequest(@NotBlank @Pattern(regexp = "APPROVE|DECLINE") String decision,
                                         @NotNull @Min(1) Integer snapshotVersion) {}

    // ---- office ----
    public record OfficeTaskSummaryDto(UUID id, String reference, String taskType, String purpose,
                                       String status, Instant dueAt, boolean overdue) {}
    public record OfficeTaskDetailDto(UUID id, String taskType, String purpose, String status, Instant dueAt,
                                      String adminNote, int approvedVersion, Map<String, Object> approvedFields) {}
    public record UpdateStatusRequest(@NotBlank @Pattern(regexp = "OPEN|IN_PROGRESS|WAITING_ON_STUDENT|DONE") String status,
                                      @Size(max = 1000) String note) {}

    // ---- structured task requests ----
    public record CreateOfficeRequest(
            @NotBlank @Pattern(regexp = "INFO_REQUEST|VISIT_INVITE|FIELD_REQUEST") String type,
            @NotBlank @Size(max = 500) String body,
            @Size(max = 120) String officeLocation,
            @Size(max = 3) List<@NotNull Instant> proposedSlots,
            @Min(1) @Max(30) Integer expiresInDays,
            @Size(max = 8) List<@NotBlank String> requestedFields,
            Map<String, String> fieldValues) {}
    public record TaskResponseDto(UUID id, String kind, String body, Instant chosenSlot, Instant createdAt) {}
    public record TaskRequestDto(UUID id, UUID taskId, UUID caseId, String caseCode, String departmentName,
                                 String type, String body, String officeLocation,
                                 List<Instant> proposedSlots, String status, Instant createdAt,
                                 Instant expiresAt, List<TaskResponseDto> responses) {}
    public record TaskRequestMetadataDto(UUID id, String type, String status,
                                         Instant createdAt, Instant expiresAt) {}
    public record RespondToRequestRequest(
            @NotBlank @Pattern(regexp = "REPLY|SLOT_CHOSEN|SLOT_DECLINED|ACKNOWLEDGED") String kind,
            @Size(max = 500) String body,
            Instant chosenSlot) {}
    public record TaskOutcomeRequest(
            @NotBlank @Pattern(regexp = "APPROVED|DECLINED|EXTENDED|NO_ACTION") String outcome,
            @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,80}") String reasonTemplate,
            @Size(max = 300) String note) {}

    // ---- supervisor ----
    public record OverdueTaskDto(UUID id, String departmentName, String taskType, String status,
                                 Instant dueAt, long daysOverdue) {}
    public record SupervisorOverviewDto(Map<String, Long> byStatus,
                                        Map<String, Map<String, Long>> byDepartment,
                                        List<OverdueTaskDto> overdue, long totalCases, long waitingOnStudent) {}

    // ---- audit ----
    public record AuditEventDto(UUID id, UUID actorId, String actorEmail, String actorRole,
                                String action, String targetType, UUID targetId,
                                Map<String, Object> metadata, Instant createdAt) {}
    public record AuditPageDto(List<AuditEventDto> items, int page, int size, long total) {}

    // ---- notifications ----
    public record NotificationDto(UUID id, String type, UUID referenceId, String message,
                                  Instant readAt, Instant createdAt) {}
    public record UnreadCountDto(long count) {}

    // ---- identity ----
    public record CreateIdentityRequest(@NotNull UUID caseId, @NotBlank @Size(min = 20, max = 2000) String reason) {}
    public record IdentityDecisionRequest(@NotBlank @Pattern(regexp = "APPROVE|REJECT") String decision) {}
    public record IdentityRequestDto(UUID id, UUID caseId, String caseCode, UUID requesterId, String requesterName,
                                     String reason, String status, UUID approverId, Instant decidedAt, Instant createdAt) {}
    public record IdentityRevealDto(UUID requestId, UUID caseId, String caseCode, String identityKey, Instant expiresAt) {}

    // ---- ai ----
    public record AiTaskSuggestionRequest(@NotNull UUID caseId) {}
    public record AiTaskSuggestionDto(String departmentCode, String taskType, String purpose, List<String> requestedFields) {}
    public record AiTaskSuggestionsResponse(List<AiTaskSuggestionDto> suggestions) {}
    public record AiCaseSummaryRequest(@NotNull UUID caseId) {}
    public record AiCaseSummaryResponse(String summary) {}
    public record AiSupervisorReportResponse(String report) {}

    // ---- supervisor escalate ----
    public record EscalateTaskRequest(@Size(max = 1000) String note) {}

    // ---- admin ----
    public record AdminUserDto(UUID id, String email, String fullName, String role,
                               UUID departmentId, String departmentName, boolean active, Instant createdAt) {}
    public record UpdateUserActiveRequest(@NotNull Boolean active) {}
    public record CreateStaffUserRequest(@NotBlank @Email String email,
                                         @NotBlank @Size(min = 2, max = 120) String fullName,
                                         @NotBlank String departmentCode,
                                         @Size(min = 8, max = 100) String password) {}

    // ---- timeline ----
    public record TimelineEventDto(UUID id, String action, String departmentName, Instant createdAt) {}
}
