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
                                 String purpose, String status, Instant dueAt) {}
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
    public record UpdateStatusRequest(@NotBlank @Pattern(regexp = "OPEN|IN_PROGRESS|DONE") String status,
                                      @Size(max = 1000) String note) {}

    // ---- supervisor ----
    public record OverdueTaskDto(UUID id, String departmentName, String taskType, String status,
                                 Instant dueAt, long daysOverdue) {}
    public record SupervisorOverviewDto(Map<String, Long> byStatus,
                                        Map<String, Map<String, Long>> byDepartment,
                                        List<OverdueTaskDto> overdue, long totalCases) {}

    // ---- audit ----
    public record AuditEventDto(UUID id, UUID actorId, String action, String targetType, UUID targetId,
                                Map<String, Object> metadata, Instant createdAt) {}
}
