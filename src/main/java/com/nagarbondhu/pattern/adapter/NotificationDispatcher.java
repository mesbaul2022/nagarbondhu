package com.nagarbondhu.pattern.adapter;

import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <h2>GoF Design Pattern: Adapter (Structural)</h2>
 *
 * <p><strong>GoF Role — Client:</strong> Broadcasts notifications uniformly across all
 * registered {@link NotificationChannel} adapters without coupling callers to specific
 * delivery mechanisms.</p>
 */
@Service
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final List<NotificationChannel> channels;

    public void dispatch(User recipient, Complaint complaint, String message) {
        if (recipient == null || message == null || message.isBlank() || channels == null) {
            return;
        }
        for (NotificationChannel channel : channels) {
            channel.dispatch(recipient, complaint, message);
        }
    }
}
