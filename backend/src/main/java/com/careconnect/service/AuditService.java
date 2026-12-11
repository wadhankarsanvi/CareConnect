package com.careconnect.service;

import com.careconnect.domain.AuditLog;
import com.careconnect.repo.AuditLogRepository;
import org.springframework.stereotype.Service;
import java.util.Map;
import java.util.UUID;

/** Records sensitive actions. Never put passwords, tokens or free-text personal details in metadata. */
@Service
public class AuditService {
    private final AuditLogRepository repo;
    public AuditService(AuditLogRepository repo) { this.repo = repo; }

    public void log(UUID actorId, String action, String targetType, UUID targetId, Map<String, Object> metadata) {
        AuditLog a = new AuditLog();
        a.setActorId(actorId);
        a.setAction(action);
        a.setTargetType(targetType);
        a.setTargetId(targetId);
        a.setMetadata(metadata == null ? Map.of() : metadata);
        repo.save(a);
    }
}
