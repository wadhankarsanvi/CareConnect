package com.careconnect.service;

import com.careconnect.domain.AuditLog;
import com.careconnect.domain.User;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.AuditLogRepository;
import com.careconnect.repo.UserRepository;
import com.careconnect.security.AuthUser;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Records and queries sensitive actions. Never put passwords, tokens or free-text personal details in metadata. */
@Service
public class AuditService {
    private final AuditLogRepository repo;
    private final UserRepository users;

    public AuditService(AuditLogRepository repo, UserRepository users) {
        this.repo = repo;
        this.users = users;
    }

    public void log(UUID actorId, String action, String targetType, UUID targetId, Map<String, Object> metadata) {
        AuditLog a = new AuditLog();
        a.setActorId(actorId);
        a.setAction(action);
        a.setTargetType(targetType);
        a.setTargetId(targetId);
        a.setMetadata(metadata == null ? Map.of() : metadata);
        repo.save(a);
    }

    @Transactional
    public AuditPageDto query(AuthUser me, String action, String targetType, UUID targetId,
                              UUID actorId, Instant from, Instant to, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);

        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            if (action != null && !action.isBlank()) preds.add(cb.equal(root.get("action"), action.trim()));
            if (targetType != null && !targetType.isBlank()) preds.add(cb.equal(root.get("targetType"), targetType.trim()));
            if (targetId != null) preds.add(cb.equal(root.get("targetId"), targetId));
            if (actorId != null) preds.add(cb.equal(root.get("actorId"), actorId));
            if (from != null) preds.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            if (to != null) preds.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
            return cb.and(preds.toArray(Predicate[]::new));
        };

        Page<AuditLog> result = repo.findAll(spec,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));

        Set<UUID> actorIds = result.getContent().stream()
                .map(AuditLog::getActorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, User> actorMap = actorIds.isEmpty() ? Map.of()
                : users.findAllById(actorIds).stream().collect(Collectors.toMap(User::getId, Function.identity()));

        List<AuditEventDto> items = result.getContent().stream().map(a -> {
            User actor = a.getActorId() == null ? null : actorMap.get(a.getActorId());
            return new AuditEventDto(
                    a.getId(),
                    a.getActorId(),
                    actor == null ? null : actor.getEmail(),
                    actor == null ? null : actor.getRole().name(),
                    a.getAction(),
                    a.getTargetType(),
                    a.getTargetId(),
                    a.getMetadata(),
                    a.getCreatedAt());
        }).toList();

        Map<String, Object> filterMeta = new LinkedHashMap<>();
        if (action != null && !action.isBlank()) filterMeta.put("action", action.trim());
        if (targetType != null && !targetType.isBlank()) filterMeta.put("targetType", targetType.trim());
        if (targetId != null) filterMeta.put("targetId", targetId.toString());
        if (actorId != null) filterMeta.put("actorId", actorId.toString());
        if (from != null) filterMeta.put("from", from.toString());
        if (to != null) filterMeta.put("to", to.toString());
        filterMeta.put("page", safePage);
        filterMeta.put("size", safeSize);
        log(me.id(), "AUDIT_VIEWED", "AUDIT_LOG", null, filterMeta);

        return new AuditPageDto(items, safePage, safeSize, result.getTotalElements());
    }
}
