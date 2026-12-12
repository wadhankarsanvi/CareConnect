package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.AiSuggestionService;
import com.careconnect.service.CaseService;
import com.careconnect.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/coordinator")
public class CoordinatorController {
    private final CaseService cases;
    private final TaskService tasks;
    private final AiSuggestionService ai;

    public CoordinatorController(CaseService cases, TaskService tasks, AiSuggestionService ai) {
        this.cases = cases; this.tasks = tasks; this.ai = ai;
    }

    @GetMapping("/cases")
    public List<CaseSummaryDto> queue() { return cases.coordinatorQueue(); }

    @GetMapping("/cases/{caseId}")
    public CaseDetailDto get(@PathVariable UUID caseId) { return cases.coordinatorGet(caseId); }

    @GetMapping("/departments")
    public List<DepartmentDto> departments() { return tasks.listDepartments(); }

    @GetMapping("/shareable-fields")
    public Map<String, Set<String>> fields() { return Map.of("fields", TaskService.ALLOWED_FIELDS); }

    @PostMapping("/cases/{caseId}/tasks") @ResponseStatus(HttpStatus.CREATED)
    public List<TaskSummaryDto> createTasks(@AuthenticationPrincipal AuthUser me, @PathVariable UUID caseId,
                                            @Valid @RequestBody CreateTasksRequest req) {
        return tasks.createTasks(me, caseId, req);
    }

    @PatchMapping("/tasks/{taskId}")
    public TaskSummaryDto updateTaskFields(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId,
                                           @Valid @RequestBody UpdateTaskFieldsRequest req) {
        return tasks.updateTaskFields(me, taskId, req);
    }

    @PostMapping("/ai/task-suggestions")
    public AiTaskSuggestionsResponse suggestTasks(@AuthenticationPrincipal AuthUser me,
                                                  @Valid @RequestBody AiTaskSuggestionRequest req) {
        return ai.suggest(me, req);
    }

    @PostMapping("/ai/case-summary")
    public AiCaseSummaryResponse summarizeCase(@AuthenticationPrincipal AuthUser me,
                                               @Valid @RequestBody AiCaseSummaryRequest req) {
        return ai.summarizeCase(me, req);
    }
}
