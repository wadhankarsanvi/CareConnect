package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.*;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.AuditLogRepository;
import com.careconnect.repo.StudentMappingRepository;
import com.careconnect.repo.SupportCaseRepository;
import com.careconnect.repo.TaskRepository;
import com.careconnect.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CaseService {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RNG = new SecureRandom();
    private static final EnumSet<TaskStatus> CLOSED =
            EnumSet.of(TaskStatus.DONE, TaskStatus.DECLINED, TaskStatus.REVOKED);

    private static final java.util.Set<String> TIMELINE_ACTIONS = java.util.Set.of(
            "CASE_CREATED", "TASK_CREATED", "TASK_FIELDS_CHANGED",
            "CONSENT_APPROVE", "CONSENT_DECLINE", "CONSENT_WITHDRAWN",
            "TASK_STATUS_CHANGED", "TASK_ESCALATED");

    private final SupportCaseRepository cases;
    private final TaskRepository tasks;
    private final StudentMappingRepository mappings;
    private final AuditLogRepository auditLogs;
    private final AuditService audit;

    public CaseService(SupportCaseRepository cases, TaskRepository tasks,
                       StudentMappingRepository mappings, AuditLogRepository auditLogs, AuditService audit) {
        this.cases = cases; this.tasks = tasks; this.mappings = mappings;
        this.auditLogs = auditLogs; this.audit = audit;
    }

    @Transactional
    public CaseCreatedResponse create(AuthUser me, CreateCaseRequest req) {
        SupportCase c = new SupportCase();
        c.setCaseCode(newCaseCode());
        c.setStudentId(me.id());          // ownership comes from the token, never the body
        c.setCategory(req.category());
        c.setSummary(req.summary().trim());
        c.setPreferredContact(req.preferredContact() == null ? "IN_APP" : req.preferredContact());
        c.setStatus(CaseStatus.OPEN);
        cases.saveAndFlush(c);
        StudentMapping mapping = new StudentMapping();
        mapping.setCaseId(c.getId());
        mapping.setStudentRef(c.getCaseCode());
        mapping.setIdentityKey(me.email());
        mappings.save(mapping);
        audit.log(me.id(), "CASE_CREATED", "CASE", c.getId(), Map.of("category", c.getCategory()));
        return new CaseCreatedResponse(c.getId(), c.getCaseCode(), c.getStatus().name(), c.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<CaseSummaryDto> listMine(AuthUser me) {
        return cases.findByStudentIdOrderByCreatedAtDesc(me.id()).stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public CaseDetailDto getMine(AuthUser me, UUID caseId) {
        SupportCase c = cases.findByIdAndStudentId(caseId, me.id())
                .orElseThrow(() -> ApiException.notFound("Case not found"));
        return detail(c);
    }

    @Transactional(readOnly = true)
    public List<TimelineEventDto> timeline(AuthUser me, UUID caseId) {
        cases.findByIdAndStudentId(caseId, me.id())
                .orElseThrow(() -> ApiException.notFound("Case not found"));
        List<Task> caseTasks = tasks.findBySupportCaseIdOrderByCreatedAtAsc(caseId);
        java.util.Map<UUID, String> deptByTask = new java.util.HashMap<>();
        List<UUID> targets = new java.util.ArrayList<>();
        targets.add(caseId);
        for (Task t : caseTasks) {
            targets.add(t.getId());
            deptByTask.put(t.getId(), t.getDepartment().getName());
        }
        return auditLogs.findByTargetIdInOrderByCreatedAtAsc(targets).stream()
                .filter(a -> TIMELINE_ACTIONS.contains(a.getAction()))
                .map(a -> new TimelineEventDto(a.getId(), a.getAction(), deptByTask.get(a.getTargetId()), a.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CaseSummaryDto> coordinatorQueue() {
        return cases.findAllByOrderByCreatedAtDesc().stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public CaseDetailDto coordinatorGet(UUID caseId) {
        return detail(cases.findById(caseId).orElseThrow(() -> ApiException.notFound("Case not found")));
    }

    /** Re-derives the case status from its tasks. Call after any task state change. */
    @Transactional
    public void recomputeStatus(SupportCase c) {
        List<Task> ts = tasks.findBySupportCaseIdOrderByCreatedAtAsc(c.getId());
        if (ts.isEmpty()) c.setStatus(CaseStatus.OPEN);
        else if (ts.stream().allMatch(t -> CLOSED.contains(t.getStatus()))) c.setStatus(CaseStatus.RESOLVED);
        else c.setStatus(CaseStatus.IN_PROGRESS);
    }

    private CaseSummaryDto summary(SupportCase c) {
        int n = tasks.findBySupportCaseIdOrderByCreatedAtAsc(c.getId()).size();
        return new CaseSummaryDto(c.getId(), c.getCaseCode(), c.getCategory(), c.getStatus().name(), n, c.getCreatedAt());
    }

    private CaseDetailDto detail(SupportCase c) {
        var ts = tasks.findBySupportCaseIdOrderByCreatedAtAsc(c.getId()).stream().map(Mapper::taskSummary).toList();
        return new CaseDetailDto(c.getId(), c.getCaseCode(), c.getCategory(), c.getSummary(),
                c.getPreferredContact(), c.getStatus().name(), c.getCreatedAt(), ts);
    }

    private String newCaseCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("CC-");
            for (int i = 0; i < 6; i++) sb.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
            if (!cases.existsByCaseCode(sb.toString())) return sb.toString();
        }
        throw new IllegalStateException("Could not generate a unique case code");
    }
}
