package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.AuditLogRepository;
import com.careconnect.service.SupervisorService;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class SupervisorController {
    private final SupervisorService supervisor;
    private final AuditLogRepository auditLogs;

    public SupervisorController(SupervisorService supervisor, AuditLogRepository auditLogs) {
        this.supervisor = supervisor; this.auditLogs = auditLogs;
    }

    @GetMapping("/supervisor/overview")
    public SupervisorOverviewDto overview() { return supervisor.overview(); }

    /** Basic recent-events feed. Filtering/search + UI are part of the remaining work. */
    @GetMapping("/audit/events")
    public List<AuditEventDto> audit(@RequestParam(defaultValue = "50") int limit) {
        return auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(0, Math.min(Math.max(limit, 1), 200))).stream()
                .map(a -> new AuditEventDto(a.getId(), a.getActorId(), a.getAction(), a.getTargetType(),
                        a.getTargetId(), a.getMetadata(), a.getCreatedAt()))
                .toList();
    }
}
