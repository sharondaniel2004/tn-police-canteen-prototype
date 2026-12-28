package com.canteen.audit;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public AuditLog record(Long actorUserId, String entityType, String entityId, String action, String detailsJson) {
        AuditLog entry = new AuditLog();
        entry.setActorUserId(actorUserId);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setAction(action);
        entry.setDetailsJson(detailsJson);
        return auditLogRepository.save(entry);
    }

    public List<AuditLog> recent() {
        return auditLogRepository.findTop50ByOrderByCreatedAtDesc();
    }
}
