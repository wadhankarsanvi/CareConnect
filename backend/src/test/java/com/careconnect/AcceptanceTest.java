package com.careconnect;

import com.careconnect.domain.AuditLog;
import com.careconnect.domain.SupportCase;
import com.careconnect.repo.AuditLogRepository;
import com.careconnect.repo.SupportCaseRepository;
import com.careconnect.repo.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AcceptanceTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void flywayProps(DynamicPropertyRegistry reg) {
        reg.add("spring.flyway.user", postgres::getUsername);
        reg.add("spring.flyway.password", postgres::getPassword);
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired SupportCaseRepository cases;
    @Autowired UserRepository users;
    @Autowired AuditLogRepository auditLogs;

    private String login(String email) throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", "Password123!"))))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void fullPrivacyAndWorkflowAcceptance() throws Exception {
        String studentToken = login("student@uni.edu");
        String student2Token = login("student2@uni.edu");
        String coordToken = login("coordinator@uni.edu");
        String feesToken = login("fees@uni.edu");
        String academicToken = login("academic@uni.edu");

        UUID studentId = users.findByEmailIgnoreCase("student@uni.edu").orElseThrow().getId();
        UUID student2Id = users.findByEmailIgnoreCase("student2@uni.edu").orElseThrow().getId();

        // 12. Coordinator calling /api/v1/office/tasks -> 403; no token -> 401
        mvc.perform(get("/api/v1/office/tasks"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/office/tasks")
                        .header("Authorization", "Bearer " + coordToken))
                .andExpect(status().isForbidden());

        // 1 & 7. Student creates a case -> 201, linked to that student; extra studentId/departmentId ignored
        String createCaseBody = json.writeValueAsString(Map.of(
                "category", "FINANCIAL",
                "summary", "I need help with my semester tuition payment schedule.",
                "preferredContact", "IN_APP",
                "studentId", student2Id.toString(),
                "departmentId", UUID.randomUUID().toString()
        ));
        MvcResult caseRes = mvc.perform(post("/api/v1/student/cases")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCaseBody))
                .andExpect(status().isCreated())
                .andReturn();
        UUID caseId = UUID.fromString(json.readTree(caseRes.getResponse().getContentAsString()).get("caseId").asText());
        SupportCase savedCase = cases.findById(caseId).orElseThrow();
        assertThat(savedCase.getStudentId()).isEqualTo(studentId);

        // 2. student2 requests student's case id -> 404
        mvc.perform(get("/api/v1/student/cases/" + caseId)
                        .header("Authorization", "Bearer " + student2Token))
                .andExpect(status().isNotFound());

        // 3. Coordinator splits a case -> tasks are AWAITING_CONSENT
        String splitBody = json.writeValueAsString(Map.of("tasks", List.of(
                Map.of(
                        "departmentCode", "FEES",
                        "taskType", "FEE_STATUS_REVIEW",
                        "purpose", "Check tuition instalment status",
                        "requestedFields", List.of("caseCode", "feeTerm"),
                        "fieldValues", Map.of("feeTerm", "2026-S1"),
                        "dueInDays", 5
                ),
                Map.of(
                        "departmentCode", "ACADEMIC",
                        "taskType", "ENROLMENT_CHECK",
                        "purpose", "Verify enrolment hold",
                        "requestedFields", List.of("caseCode", "courseCode"),
                        "fieldValues", Map.of("courseCode", "CS101"),
                        "dueInDays", 5
                )
        )));
        MvcResult splitRes = mvc.perform(post("/api/v1/coordinator/cases/" + caseId + "/tasks")
                        .header("Authorization", "Bearer " + coordToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(splitBody))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode createdTasks = json.readTree(splitRes.getResponse().getContentAsString());
        assertThat(createdTasks).hasSize(2);
        assertThat(createdTasks.get(0).get("status").asText()).isEqualTo("AWAITING_CONSENT");
        assertThat(createdTasks.get(1).get("status").asText()).isEqualTo("AWAITING_CONSENT");

        UUID feesTaskId = UUID.fromString(createdTasks.get(0).get("id").asText());
        UUID academicTaskId = UUID.fromString(createdTasks.get(1).get("id").asText());

        // 4. Fees staff GET task before consent -> 404
        mvc.perform(get("/api/v1/office/tasks/" + feesTaskId)
                        .header("Authorization", "Bearer " + feesToken))
                .andExpect(status().isNotFound());

        // 8. Consent with wrong snapshotVersion -> 409
        mvc.perform(post("/api/v1/student/tasks/" + feesTaskId + "/consent")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("decision", "APPROVE", "snapshotVersion", 99))))
                .andExpect(status().isConflict());

        // 5. Student approves FEES only -> fees staff sees it; academic staff cannot see FEES or ACADEMIC
        mvc.perform(post("/api/v1/student/tasks/" + feesTaskId + "/consent")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("decision", "APPROVE", "snapshotVersion", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        mvc.perform(get("/api/v1/office/tasks")
                        .header("Authorization", "Bearer " + feesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + feesTaskId + "')]").exists());

        mvc.perform(get("/api/v1/office/tasks")
                        .header("Authorization", "Bearer " + academicToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + feesTaskId + "')]").doesNotExist());

        mvc.perform(get("/api/v1/office/tasks/" + feesTaskId)
                        .header("Authorization", "Bearer " + academicToken))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/office/tasks/" + academicTaskId)
                        .header("Authorization", "Bearer " + feesToken))
                .andExpect(status().isNotFound());

        // 6. Fees staff response contains ONLY the approved field keys
        MvcResult officeDetailRes = mvc.perform(get("/api/v1/office/tasks/" + feesTaskId)
                        .header("Authorization", "Bearer " + feesToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode approvedFields = json.readTree(officeDetailRes.getResponse().getContentAsString()).get("approvedFields");
        assertThat(approvedFields.fieldNames()).toIterable().containsExactlyInAnyOrderElementsOf(Set.of("caseCode", "feeTerm"));

        // 9. Withdraw -> task REVOKED, subsequent office GET and PATCH -> 404
        mvc.perform(post("/api/v1/student/tasks/" + feesTaskId + "/withdraw")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));

        mvc.perform(get("/api/v1/office/tasks/" + feesTaskId)
                        .header("Authorization", "Bearer " + feesToken))
                .andExpect(status().isNotFound());

        mvc.perform(patch("/api/v1/office/tasks/" + feesTaskId + "/status")
                        .header("Authorization", "Bearer " + feesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("status", "IN_PROGRESS"))))
                .andExpect(status().isNotFound());

        // 10. Invalid status transition DONE -> OPEN -> 400
        mvc.perform(post("/api/v1/student/tasks/" + academicTaskId + "/consent")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("decision", "APPROVE", "snapshotVersion", 1))))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/v1/office/tasks/" + academicTaskId + "/status")
                        .header("Authorization", "Bearer " + academicToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("status", "DONE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mvc.perform(patch("/api/v1/office/tasks/" + academicTaskId + "/status")
                        .header("Authorization", "Bearer " + academicToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("status", "OPEN"))))
                .andExpect(status().isBadRequest());

        // 11. Audit events exist for CASE_CREATED, CONSENT_APPROVE, TASK_ACCESS_DENIED, and metadata contains no "summary"
        List<AuditLog> logs = auditLogs.findAll();
        assertThat(logs).extracting(AuditLog::getAction)
                .contains("CASE_CREATED", "CONSENT_APPROVE", "TASK_ACCESS_DENIED");
        assertThat(logs).allSatisfy(l -> {
            if (l.getMetadata() != null) {
                assertThat(l.getMetadata()).doesNotContainKey("summary");
            }
        });
    }
}
