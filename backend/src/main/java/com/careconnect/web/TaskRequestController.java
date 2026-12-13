package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.TaskRequestService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TaskRequestController {
    private final TaskRequestService requests;

    public TaskRequestController(TaskRequestService requests) {
        this.requests = requests;
    }

    @PostMapping("/office/tasks/{taskId}/requests")
    public TaskRequestDto create(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId,
                                 @Valid @RequestBody CreateOfficeRequest req) {
        return requests.create(me, taskId, req);
    }

    @GetMapping("/office/tasks/{taskId}/requests")
    public List<TaskRequestDto> staffThread(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId) {
        return requests.staffThread(me, taskId);
    }

    @GetMapping("/student/tasks/{taskId}/requests")
    public List<TaskRequestDto> studentThread(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId) {
        return requests.studentThread(me, taskId);
    }

    @GetMapping("/student/requests")
    public List<TaskRequestDto> studentRequests(@AuthenticationPrincipal AuthUser me) {
        return requests.studentRequests(me);
    }

    @PostMapping("/student/requests/{requestId}/respond")
    public TaskResponseDto respond(@AuthenticationPrincipal AuthUser me, @PathVariable UUID requestId,
                                   @Valid @RequestBody RespondToRequestRequest req) {
        return requests.respond(me, requestId, req);
    }

    @GetMapping("/coordinator/tasks/{taskId}/requests")
    public List<TaskRequestMetadataDto> coordinatorMetadata(@AuthenticationPrincipal AuthUser me,
                                                            @PathVariable UUID taskId) {
        return requests.coordinatorMetadata(me, taskId);
    }

    @PostMapping("/office/tasks/{taskId}/outcome")
    public TaskRequestDto outcome(@AuthenticationPrincipal AuthUser me, @PathVariable UUID taskId,
                                  @Valid @RequestBody TaskOutcomeRequest req) {
        return requests.setOutcome(me, taskId, req);
    }
}
