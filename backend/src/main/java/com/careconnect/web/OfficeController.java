package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.OfficeService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/office")
public class OfficeController {
    private final OfficeService office;
    public OfficeController(OfficeService office) { this.office = office; }

    @GetMapping("/tasks")
    public List<OfficeTaskSummaryDto> list(@AuthenticationPrincipal AuthUser me) { return office.list(me); }

    @GetMapping("/tasks/{taskId}")
    public OfficeTaskDetailDto get(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId) {
        return office.get(me, taskId);
    }

    @PatchMapping("/tasks/{taskId}/status")
    public OfficeTaskDetailDto status(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId,
                                      @Valid @RequestBody UpdateStatusRequest req) {
        return office.updateStatus(me, taskId, req);
    }
}
