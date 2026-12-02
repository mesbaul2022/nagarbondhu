package com.nagarbondhu.pattern.adapter;

import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * <h2>GoF Design Pattern: Adapter (Structural)</h2>
 *
 * <p><strong>GoF Role — Adapter:</strong> Translates {@link NotificationChannel#dispatch}
 * calls into {@link LegacyEmailClient#sendPlainEmail(String, String, String)} invocations.</p>
 */
@Component
@RequiredArgsConstructor
public class EmailNotificationAdapter implements NotificationChannel {

    private final LegacyEmailClient legacyEmailClient;

    @Override
    public void dispatch(User recipient, Complaint complaint, String message) {
        if (recipient == null || recipient.getEmail() == null || recipient.getEmail().isBlank()
                || message == null || message.isBlank()) {
            return;
        }

        String subject = (complaint != null && complaint.getTrackingNo() != null)
                ? "NagarBondhu Complaint Update [" + complaint.getTrackingNo() + "]"
                : "NagarBondhu Notification";

        String recipientName = recipient.getName() != null ? recipient.getName() : "Citizen";
        String body = "Hello " + recipientName + ",\n\n" + message.trim();

        legacyEmailClient.sendPlainEmail(recipient.getEmail(), subject, body);
    }
}
