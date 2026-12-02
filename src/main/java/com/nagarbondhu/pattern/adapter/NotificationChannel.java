package com.nagarbondhu.pattern.adapter;

import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.User;

/**
 * <h2>GoF Design Pattern: Adapter (Structural)</h2>
 *
 * <p><strong>GoF Role — Target:</strong> Defines the unified notification delivery contract
 * used by application services to notify recipients across heterogeneous delivery channels.</p>
 */
public interface NotificationChannel {

    /**
     * Dispatches a notification message for a complaint to the target recipient.
     *
     * @param recipient the user receiving the notification
     * @param complaint the related complaint (optional)
     * @param message   the notification message text
     */
    void dispatch(User recipient, Complaint complaint, String message);
}
