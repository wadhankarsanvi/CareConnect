package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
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

    public CoordinatorController(CaseService cases, TaskService tasks) { this.cases = cases; this.tasks = tasks; }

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

    // TODO(remaining): POST /ai/task-suggestions  (see PROMPTS.md, prompt 4)
}
