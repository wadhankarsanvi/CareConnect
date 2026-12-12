package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.CaseService;
import com.careconnect.service.ConsentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/student")
public class StudentController {
    private final CaseService cases;
    private final ConsentService consent;

    public StudentController(CaseService cases, ConsentService consent) { this.cases = cases; this.consent = consent; }

    @PostMapping("/cases") @ResponseStatus(HttpStatus.CREATED)
    public CaseCreatedResponse create(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody CreateCaseRequest req) {
        return cases.create(me, req);
    }

    @GetMapping("/cases")
    public List<CaseSummaryDto> list(@AuthenticationPrincipal AuthUser me) { return cases.listMine(me); }

    @GetMapping("/cases/{caseId}")
    public CaseDetailDto get(@AuthenticationPrincipal AuthUser me, @PathVariable UUID caseId) {
        return cases.getMine(me, caseId);
    }

    @GetMapping("/cases/{caseId}/timeline")
    public List<TimelineEventDto> timeline(@AuthenticationPrincipal AuthUser me, @PathVariable UUID caseId) {
        return cases.timeline(me, caseId);
    }

    @GetMapping("/tasks/pending-consent")
    public List<ConsentPreviewDto> pending(@AuthenticationPrincipal AuthUser me) { return consent.pending(me); }

    @PostMapping("/tasks/{taskId}/consent")
    public TaskSummaryDto decide(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId,
                                 @Valid @RequestBody ConsentDecisionRequest req) {
        return consent.decide(me, taskId, req);
    }

    @PostMapping("/tasks/{taskId}/withdraw")
    public TaskSummaryDto withdraw(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId) {
        return consent.withdraw(me, taskId);
    }
}
