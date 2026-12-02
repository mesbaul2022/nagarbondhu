package com.nagarbondhu.pattern.adapter;

import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.Notification;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * <h2>GoF Design Pattern: Adapter (Structural)</h2>
 *
 * <p><strong>GoF Role — Adapter:</strong> Adapts {@link NotificationRepository} (Adaptee)
 * to the {@link NotificationChannel} target interface to persist in-app notifications in PostgreSQL.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InAppNotificationAdapter implements NotificationChannel {

    private static final int MAX_MESSAGE_LENGTH = 500;

    private final NotificationRepository notificationRepository;

    @Override
    public void dispatch(User recipient, Complaint complaint, String message) {
        if (recipient == null || message == null || message.isBlank()) {
            return;
        }
        String trimmed = message.trim();
        String safeMessage = trimmed.length() > MAX_MESSAGE_LENGTH
                ? trimmed.substring(0, MAX_MESSAGE_LENGTH)
                : trimmed;

        Notification notification = Notification.builder()
                .user(recipient)
                .complaint(complaint)
                .message(safeMessage)
                .read(false)
                .build();

        notificationRepository.save(notification);
        log.debug("Persisted in-app notification for user {} (complaint={})",
                recipient.getEmail(), complaint != null ? complaint.getTrackingNo() : null);
    }
}
