package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.SupervisorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class SupervisorController {
    private final SupervisorService supervisor;

    public SupervisorController(SupervisorService supervisor) {
        this.supervisor = supervisor;
    }

    @GetMapping("/supervisor/overview")
    public SupervisorOverviewDto overview(@AuthenticationPrincipal AuthUser me) {
        return supervisor.overview(me);
    }

    @PostMapping("/supervisor/tasks/{id}/escalate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void escalate(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id,
                         @Valid @RequestBody(required = false) EscalateTaskRequest req) {
        supervisor.escalate(me, id, req == null ? new EscalateTaskRequest(null) : req);
    }

    @PostMapping("/supervisor/ai/report")
    public AiSupervisorReportResponse aiReport(@AuthenticationPrincipal AuthUser me) {
        return supervisor.aiReport(me);
    }
}
