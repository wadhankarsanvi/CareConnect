package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.*;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.*;
import com.careconnect.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class IdentityService {
    private static final long REVEAL_WINDOW_HOURS = 24;

    private final IdentityAccessRequestRepository requests;
    private final StudentMappingRepository mappings;
    private final SupportCaseRepository cases;
    private final UserRepository users;
    private final AuditService audit;

    public IdentityService(IdentityAccessRequestRepository requests, StudentMappingRepository mappings,
                           SupportCaseRepository cases, UserRepository users, AuditService audit) {
        this.requests = requests;
        this.mappings = mappings;
        this.cases = cases;
        this.users = users;
        this.audit = audit;
    }

    @Transactional
    public IdentityRequestDto createRequest(AuthUser me, CreateIdentityRequest req) {
        SupportCase c = cases.findById(req.caseId())
                .orElseThrow(() -> ApiException.notFound("Case not found"));
        String reason = req.reason().trim();
        if (reason.length() < 20) {
            throw ApiException.badRequest("Reason must be at least 20 characters");
        }
        IdentityAccessRequest r = new IdentityAccessRequest();
        r.setCaseId(c.getId());
        r.setRequesterId(me.id());
        r.setReason(reason);
        r.setStatus(IdentityRequestStatus.PENDING);
        requests.saveAndFlush(r);
        audit.log(me.id(), "IDENTITY_REQUESTED", "IDENTITY_REQUEST", r.getId(), Map.of("caseId", c.getId()));
        return toDto(r);
    }

    @Transactional(readOnly = true)
    public List<IdentityRequestDto> listRequests(AuthUser me) {
        List<IdentityAccessRequest> rows = me.role() == Role.IDENTITY_OFFICER
                ? requests.findAllByOrderByCreatedAtDesc().stream()
                        .sorted(Comparator.comparing((IdentityAccessRequest r) -> r.getStatus() != IdentityRequestStatus.PENDING))
                        .toList()
                : requests.findByRequesterIdOrderByCreatedAtDesc(me.id());
        return rows.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public IdentityRequestDto getRequest(AuthUser me, UUID id) {
        IdentityAccessRequest r = requests.findById(id)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
        if (me.role() != Role.IDENTITY_OFFICER && !r.getRequesterId().equals(me.id())) {
            throw ApiException.notFound("Request not found");
        }
        return toDto(r);
    }

    @Transactional
    public IdentityRequestDto decide(AuthUser me, UUID id, IdentityDecisionRequest req) {
        IdentityAccessRequest r = requests.findById(id)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
        if (r.getRequesterId().equals(me.id())) {
            throw ApiException.forbidden("Requester cannot approve or reject their own request");
        }
        if (r.getStatus() != IdentityRequestStatus.PENDING) {
            throw ApiException.badRequest("Request has already been decided");
        }
        boolean approve = "APPROVE".equals(req.decision());
        r.setStatus(approve ? IdentityRequestStatus.APPROVED : IdentityRequestStatus.REJECTED);
        r.setApproverId(me.id());
        r.setDecidedAt(Instant.now());
        requests.saveAndFlush(r);
        audit.log(me.id(), approve ? "IDENTITY_APPROVED" : "IDENTITY_REJECTED",
                "IDENTITY_REQUEST", r.getId(), Map.of("caseId", r.getCaseId()));
        return toDto(r);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public IdentityRevealDto reveal(AuthUser me, UUID id) {
        IdentityAccessRequest r = requests.findById(id)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
        if (!r.getRequesterId().equals(me.id())) {
            throw ApiException.notFound("Request not found");
        }
        Instant cutoff = Instant.now().minus(REVEAL_WINDOW_HOURS, ChronoUnit.HOURS);
        if (r.getStatus() != IdentityRequestStatus.APPROVED || r.getDecidedAt() == null || !r.getDecidedAt().isAfter(cutoff)) {
            audit.log(me.id(), "IDENTITY_LOOKUP_DENIED", "IDENTITY_REQUEST", r.getId(),
                    Map.of("status", r.getStatus().name()));
            throw ApiException.forbidden("Identity access is not approved or has expired");
        }
        StudentMapping mapping = mappings.findByCaseId(r.getCaseId())
                .orElseThrow(() -> ApiException.notFound("Identity mapping not found"));
        audit.log(me.id(), "IDENTITY_REVEALED", "IDENTITY_REQUEST", r.getId(), Map.of("caseId", r.getCaseId()));
        return new IdentityRevealDto(r.getId(), r.getCaseId(), mapping.getStudentRef(),
                mapping.getIdentityKey(), r.getDecidedAt().plus(REVEAL_WINDOW_HOURS, ChronoUnit.HOURS));
    }

    private IdentityRequestDto toDto(IdentityAccessRequest r) {
        String caseCode = cases.findById(r.getCaseId()).map(SupportCase::getCaseCode).orElse("—");
        String requesterName = users.findById(r.getRequesterId()).map(User::getFullName).orElse("Unknown");
        return new IdentityRequestDto(r.getId(), r.getCaseId(), caseCode, r.getRequesterId(),
                requesterName, r.getReason(), r.getStatus().name(), r.getApproverId(),
                r.getDecidedAt(), r.getCreatedAt());
    }
}
