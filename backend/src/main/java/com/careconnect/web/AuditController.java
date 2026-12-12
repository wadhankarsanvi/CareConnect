package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.AuditService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {
    private final AuditService audit;

    public AuditController(AuditService audit) {
        this.audit = audit;
    }

    @GetMapping("/events")
    public AuditPageDto events(@AuthenticationPrincipal AuthUser me,
                               @RequestParam(required = false) String action,
                               @RequestParam(required = false) String targetType,
                               @RequestParam(required = false) UUID targetId,
                               @RequestParam(required = false) UUID actorId,
                               @RequestParam(required = false) Instant from,
                               @RequestParam(required = false) Instant to,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "25") int size) {
        return audit.query(me, action, targetType, targetId, actorId, from, to, page, size);
    }
}
