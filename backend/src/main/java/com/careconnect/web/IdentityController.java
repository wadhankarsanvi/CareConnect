package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.IdentityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/identity")
public class IdentityController {
    private final IdentityService identity;

    public IdentityController(IdentityService identity) {
        this.identity = identity;
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('COORDINATOR')")
    public IdentityRequestDto create(@AuthenticationPrincipal AuthUser me,
                                     @Valid @RequestBody CreateIdentityRequest req) {
        return identity.createRequest(me, req);
    }

    @GetMapping("/requests")
    @PreAuthorize("hasAnyRole('IDENTITY_OFFICER', 'COORDINATOR')")
    public List<IdentityRequestDto> list(@AuthenticationPrincipal AuthUser me) {
        return identity.listRequests(me);
    }

    @GetMapping("/requests/{id}")
    @PreAuthorize("hasAnyRole('IDENTITY_OFFICER', 'COORDINATOR')")
    public IdentityRequestDto get(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id) {
        return identity.getRequest(me, id);
    }

    @PostMapping("/requests/{id}/decision")
    @PreAuthorize("hasRole('IDENTITY_OFFICER')")
    public IdentityRequestDto decide(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id,
                                     @Valid @RequestBody IdentityDecisionRequest req) {
        return identity.decide(me, id, req);
    }

    @GetMapping("/requests/{id}/identity")
    @PreAuthorize("hasRole('COORDINATOR')")
    public IdentityRevealDto reveal(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id) {
        return identity.reveal(me, id);
    }
}
