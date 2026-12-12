package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.domain.Notification;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {
    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional
    public void notify(UUID recipientId, String type, UUID referenceId, String message) {
        Notification n = new Notification();
        n.setRecipientId(recipientId);
        n.setType(type);
        n.setReferenceId(referenceId);
        n.setMessage(message != null && message.length() > 255 ? message.substring(0, 255) : message);
        notifications.save(n);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> listLatest(UUID recipientId) {
        return notifications.findTop50ByRecipientIdOrderByCreatedAtDesc(recipientId).stream()
                .map(NotificationService::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public UnreadCountDto unreadCount(UUID recipientId) {
        return new UnreadCountDto(notifications.countByRecipientIdAndReadAtIsNull(recipientId));
    }

    @Transactional
    public NotificationDto markRead(UUID recipientId, UUID notificationId) {
        Notification n = notifications.findById(notificationId)
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (!n.getRecipientId().equals(recipientId)) {
            throw ApiException.notFound("Notification not found");
        }
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
            notifications.save(n);
        }
        return toDto(n);
    }

    @Transactional
    public void markAllRead(UUID recipientId) {
        List<Notification> unread = notifications.findByRecipientIdAndReadAtIsNull(recipientId);
        if (unread.isEmpty()) return;
        Instant now = Instant.now();
        unread.forEach(n -> n.setReadAt(now));
        notifications.saveAll(unread);
    }

    private static NotificationDto toDto(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getReferenceId(),
                n.getMessage(), n.getReadAt(), n.getCreatedAt());
    }
}
