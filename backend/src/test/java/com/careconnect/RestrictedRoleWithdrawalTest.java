package com.careconnect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class RestrictedRoleWithdrawalTest {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", () -> "careconnect_app");
        properties.add("spring.datasource.password", () -> "careconnect_app");
        properties.add("spring.flyway.url", postgres::getJdbcUrl);
        properties.add("spring.flyway.user", postgres::getUsername);
        properties.add("spring.flyway.password", postgres::getPassword);
        properties.add("spring.flyway.placeholders.app_db_password", () -> "careconnect_app");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", "Password123!"))))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void restrictedRoleSupportsConsentAndStructuredRequestWorkflow() throws Exception {
        String student = login("student@uni.edu");
        String otherStudent = login("student2@uni.edu");
        String coordinator = login("coordinator@uni.edu");
        String fees = login("fees@uni.edu");
        String academic = login("academic@uni.edu");
        String supervisor = login("supervisor@uni.edu");

        MvcResult caseResult = mvc.perform(post("/api/v1/student/cases")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "category", "FINANCIAL",
                                "summary", "I need help with my tuition payment schedule.",
                                "preferredContact", "IN_APP"))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID caseId = UUID.fromString(json.readTree(caseResult.getResponse().getContentAsString())
                .get("caseId").asText());

        MvcResult taskResult = mvc.perform(post("/api/v1/coordinator/cases/" + caseId + "/tasks")
                        .header("Authorization", "Bearer " + coordinator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("tasks", List.of(
                                Map.of("departmentCode", "FEES",
                                        "taskType", "FEE_REVIEW",
                                        "purpose", "Review tuition payment details",
                                        "requestedFields", List.of("caseCode", "feeTerm"),
                                        "fieldValues", Map.of("feeTerm", "2026-S1")),
                                Map.of("departmentCode", "ACADEMIC",
                                        "taskType", "STUDY_REVIEW",
                                        "purpose", "Review academic support needs",
                                        "requestedFields", List.of("caseCode", "category")))))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode tasks = json.readTree(taskResult.getResponse().getContentAsString());
        UUID taskId = UUID.fromString(tasks.get(0).get("id").asText());
        UUID academicTaskId = UUID.fromString(tasks.get(1).get("id").asText());

        mvc.perform(post("/api/v1/student/tasks/" + taskId + "/consent")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("decision", "APPROVE", "snapshotVersion", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
        mvc.perform(post("/api/v1/student/tasks/" + academicTaskId + "/consent")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("decision", "APPROVE", "snapshotVersion", 1))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/office/tasks/" + taskId + "/requests")
                        .header("Authorization", "Bearer " + academic))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/student/tasks/" + taskId + "/requests")
                        .header("Authorization", "Bearer " + otherStudent))
                .andExpect(status().isNotFound());

        String privateRequestText = "REQUEST_BODY_SECRET_7F21";
        MvcResult requestResult = mvc.perform(post("/api/v1/office/tasks/" + taskId + "/requests")
                        .header("Authorization", "Bearer " + fees)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "type", "INFO_REQUEST",
                                "body", privateRequestText))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        UUID requestId = UUID.fromString(json.readTree(requestResult.getResponse().getContentAsString())
                .get("id").asText());

        mvc.perform(get("/api/v1/coordinator/tasks/" + taskId + "/requests")
                        .header("Authorization", "Bearer " + coordinator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("INFO_REQUEST"))
                .andExpect(jsonPath("$[0].body").doesNotExist())
                .andExpect(jsonPath("$[0].responses").doesNotExist());

        MvcResult studentNotifications = mvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + student))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(studentNotifications.getResponse().getContentAsString().contains(privateRequestText));

        MvcResult waitingTask = mvc.perform(get("/api/v1/office/tasks/" + taskId)
                        .header("Authorization", "Bearer " + fees))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_ON_STUDENT"))
                .andReturn();
        Instant dueBeforeWait = Instant.parse(json.readTree(waitingTask.getResponse().getContentAsString())
                .get("dueAt").asText());
        Thread.sleep(1100);

        String privateReplyText = "REPLY_BODY_SECRET_93B4";
        mvc.perform(post("/api/v1/student/requests/" + requestId + "/respond")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "kind", "REPLY",
                                "body", privateReplyText))))
                .andExpect(status().isOk());

        MvcResult resumedTask = mvc.perform(get("/api/v1/office/tasks/" + taskId)
                        .header("Authorization", "Bearer " + fees))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andReturn();
        Instant dueAfterWait = Instant.parse(json.readTree(resumedTask.getResponse().getContentAsString())
                .get("dueAt").asText());
        assertTrue(dueAfterWait.isAfter(dueBeforeWait), "waiting time should extend the task due date");

        MvcResult staffNotifications = mvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + fees))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(staffNotifications.getResponse().getContentAsString().contains(privateReplyText));
        MvcResult requestAudit = mvc.perform(get("/api/v1/audit/events")
                        .header("Authorization", "Bearer " + supervisor)
                        .param("targetType", "TASK_REQUEST")
                        .param("targetId", requestId.toString()))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(requestAudit.getResponse().getContentAsString().contains(privateRequestText));
        assertFalse(requestAudit.getResponse().getContentAsString().contains(privateReplyText));

        mvc.perform(post("/api/v1/office/tasks/" + taskId + "/requests")
                        .header("Authorization", "Bearer " + fees)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "type", "FIELD_REQUEST",
                                "body", "Please share your current study semester.",
                                "requestedFields", List.of("semester"),
                                "fieldValues", Map.of("semester", "2026-S1")))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/office/tasks/" + taskId)
                        .header("Authorization", "Bearer " + fees))
                .andExpect(status().isNotFound());

        MvcResult pendingConsent = mvc.perform(get("/api/v1/student/tasks/pending-consent")
                        .header("Authorization", "Bearer " + student))
                .andExpect(status().isOk())
                .andReturn();
        int snapshotVersion = json.readTree(pendingConsent.getResponse().getContentAsString()).get(0)
                .get("snapshotVersion").asInt();
        mvc.perform(post("/api/v1/student/tasks/" + taskId + "/consent")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "decision", "APPROVE", "snapshotVersion", snapshotVersion))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        Instant proposedSlot = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        MvcResult visitRequest = mvc.perform(post("/api/v1/office/tasks/" + taskId + "/requests")
                        .header("Authorization", "Bearer " + fees)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "type", "VISIT_INVITE",
                                "body", "Please visit the student support office.",
                                "officeLocation", "Student Support Office",
                                "proposedSlots", List.of(proposedSlot.toString())))))
                .andExpect(status().isOk())
                .andReturn();
        UUID visitRequestId = UUID.fromString(json.readTree(visitRequest.getResponse().getContentAsString())
                .get("id").asText());

        mvc.perform(post("/api/v1/student/requests/" + visitRequestId + "/respond")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "kind", "SLOT_CHOSEN",
                                "chosenSlot", proposedSlot.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("SLOT_CHOSEN"));

        mvc.perform(get("/api/v1/office/tasks/" + taskId)
                        .header("Authorization", "Bearer " + fees))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mvc.perform(post("/api/v1/office/tasks/" + taskId + "/outcome")
                        .header("Authorization", "Bearer " + fees)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "outcome", "APPROVED",
                                "reasonTemplate", "SUPPORT_COMPLETED",
                                "note", "The review is complete."))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("OUTCOME"));

        MvcResult studentThread = mvc.perform(get("/api/v1/student/tasks/" + taskId + "/requests")
                        .header("Authorization", "Bearer " + student))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(studentThread.getResponse().getContentAsString()
                .contains("APPROVED: SUPPORT_COMPLETED"));

        mvc.perform(post("/api/v1/student/tasks/" + taskId + "/withdraw")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.consentActive").value(false));
        mvc.perform(get("/api/v1/office/tasks/" + taskId)
                        .header("Authorization", "Bearer " + fees))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/office/tasks/" + taskId + "/requests")
                        .header("Authorization", "Bearer " + fees))
                .andExpect(status().isNotFound());

        MvcResult pendingRequest = mvc.perform(post("/api/v1/office/tasks/" + academicTaskId + "/requests")
                        .header("Authorization", "Bearer " + academic)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "type", "INFO_REQUEST",
                                "body", "Please confirm your preferred appointment time."))))
                .andExpect(status().isOk())
                .andReturn();
        UUID pendingRequestId = UUID.fromString(json.readTree(pendingRequest.getResponse().getContentAsString())
                .get("id").asText());

        mvc.perform(post("/api/v1/student/tasks/" + academicTaskId + "/withdraw")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"))
                .andExpect(jsonPath("$.consentActive").value(false));

        mvc.perform(get("/api/v1/student/tasks/" + academicTaskId + "/requests")
                        .header("Authorization", "Bearer " + student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + pendingRequestId + "')].status").value("CANCELLED"));
        mvc.perform(get("/api/v1/office/tasks/" + academicTaskId + "/requests")
                        .header("Authorization", "Bearer " + academic))
                .andExpect(status().isNotFound());
    }
}
