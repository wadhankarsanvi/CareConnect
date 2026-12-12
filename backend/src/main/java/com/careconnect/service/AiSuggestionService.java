package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.Department;
import com.careconnect.domain.SupportCase;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.DepartmentRepository;
import com.careconnect.repo.SupportCaseRepository;
import com.careconnect.security.AuthUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AiSuggestionService {
    private static final Logger log = LoggerFactory.getLogger(AiSuggestionService.class);
    private static final Pattern EMAIL_RE = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
    private static final Pattern PHONE_RE = Pattern.compile("(?:\\+?\\d[\\d\\s().-]{6,}\\d)");
    private static final Pattern TASK_TYPE_RE = Pattern.compile("^[A-Z_]{3,60}$");
    private static final int MAX_SUMMARY_CHARS = 600;
    private static final int MAX_SUGGESTIONS = 5;

    private final SupportCaseRepository cases;
    private final DepartmentRepository departments;
    private final AuditService audit;
    private final ObjectMapper json;
    private final AiClient ai;

    public AiSuggestionService(SupportCaseRepository cases,
                               DepartmentRepository departments,
                               AuditService audit,
                               ObjectMapper json,
                               AiClient ai) {
        this.cases = cases;
        this.departments = departments;
        this.audit = audit;
        this.json = json;
        this.ai = ai;
    }

    @Transactional
    public AiTaskSuggestionsResponse suggest(AuthUser me, AiTaskSuggestionRequest req) {
        SupportCase c = cases.findById(req.caseId())
                .orElseThrow(() -> ApiException.notFound("Case not found"));

        Set<String> allowedDepts = departments.findByActiveTrueOrderByName().stream()
                .map(Department::getCode)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        String systemPrompt = buildSystemPrompt(allowedDepts);
        String userPrompt = "Category: " + c.getCategory() + "\nSummary: " + minimiseSummary(c.getSummary());

        String content = ai.chat(systemPrompt, userPrompt, true);
        List<AiTaskSuggestionDto> valid;
        try {
            AiTaskSuggestionsResponse parsed = json.readValue(content, AiTaskSuggestionsResponse.class);
            valid = validateAndFilter(parsed == null ? List.of() : parsed.suggestions(), allowedDepts);
        } catch (Exception e) {
            log.warn("Failed to parse AI task suggestions JSON: {}", e.getMessage());
            throw ApiException.serviceUnavailable("AI unavailable");
        }

        audit.log(me.id(), "AI_SUGGESTIONS_GENERATED", "CASE", c.getId(), Map.of("count", valid.size()));
        return new AiTaskSuggestionsResponse(valid);
    }

    @Transactional
    public AiCaseSummaryResponse summarizeCase(AuthUser me, AiCaseSummaryRequest req) {
        SupportCase c = cases.findById(req.caseId())
                .orElseThrow(() -> ApiException.notFound("Case not found"));

        String systemPrompt = "You are a university student-support coordinator assistant. "
                + "Write a neutral, factual 3 to 4 line summary of the student request below. "
                + "Do not include any personal identifiers or speculate beyond what is stated.";
        String userPrompt = "Category: " + c.getCategory() + "\nSummary: " + minimiseSummary(c.getSummary());

        String summary = ai.chat(systemPrompt, userPrompt, false);
        long lines = summary.lines().filter(l -> !l.isBlank()).count();
        audit.log(me.id(), "AI_CASE_SUMMARY_GENERATED", "CASE", c.getId(), Map.of("lines", lines));
        return new AiCaseSummaryResponse(summary);
    }

    private List<AiTaskSuggestionDto> validateAndFilter(List<AiTaskSuggestionDto> raw, Set<String> allowedDepts) {
        if (raw == null || raw.isEmpty()) return List.of();
        List<AiTaskSuggestionDto> valid = new ArrayList<>();
        int dropped = 0;

        for (AiTaskSuggestionDto s : raw) {
            if (valid.size() >= MAX_SUGGESTIONS) break;
            if (s == null || s.departmentCode() == null || s.taskType() == null
                    || s.purpose() == null || s.purpose().isBlank()
                    || s.requestedFields() == null || s.requestedFields().isEmpty()) {
                dropped++;
                continue;
            }
            String dept = s.departmentCode().trim().toUpperCase();
            String taskType = s.taskType().trim().toUpperCase();
            String purpose = s.purpose().trim();
            if (purpose.length() > 500) purpose = purpose.substring(0, 500);

            List<String> fields = s.requestedFields().stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .distinct()
                    .toList();

            if (!allowedDepts.contains(dept)
                    || !TASK_TYPE_RE.matcher(taskType).matches()
                    || fields.isEmpty()
                    || !TaskService.ALLOWED_FIELDS.containsAll(fields)) {
                dropped++;
                continue;
            }
            valid.add(new AiTaskSuggestionDto(dept, taskType, purpose, fields));
        }

        if (dropped > 0) {
            log.warn("Dropped {} invalid AI task suggestion(s)", dropped);
        }
        return valid;
    }

    private static String buildSystemPrompt(Set<String> allowedDepts) {
        return "You are a university student-support triage assistant. "
                + "Return ONLY valid JSON matching {\"suggestions\":[{\"departmentCode\":\"\",\"taskType\":\"\",\"purpose\":\"\",\"requestedFields\":[\"\"]}]}. "
                + "Return at most " + MAX_SUGGESTIONS + " suggestions. "
                + "Allowed departmentCode values: " + String.join(", ", allowedDepts) + ". "
                + "taskType must match ^[A-Z_]{3,60}$. "
                + "Allowed requestedFields values: " + String.join(", ", TaskService.ALLOWED_FIELDS) + ". "
                + "Only request the minimum fields needed.";
    }

    static String minimiseSummary(String summary) {
        if (summary == null) return "";
        String cleaned = EMAIL_RE.matcher(summary).replaceAll("[redacted-email]");
        cleaned = PHONE_RE.matcher(cleaned).replaceAll("[redacted-phone]");
        cleaned = cleaned.trim();
        return cleaned.length() > MAX_SUMMARY_CHARS ? cleaned.substring(0, MAX_SUMMARY_CHARS) : cleaned;
    }
}
