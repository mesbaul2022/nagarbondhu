package com.nagarbondhu.service;

import com.nagarbondhu.dto.response.NotificationListResponse;
import com.nagarbondhu.dto.response.NotificationResponse;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.Notification;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.exception.ResourceNotFoundException;
import com.nagarbondhu.exception.UnauthorizedAccessException;
import com.nagarbondhu.repository.NotificationRepository;
import com.nagarbondhu.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public NotificationListResponse getUserNotifications(String userEmail) {
        User user = findUserByEmail(userEmail);
        List<NotificationResponse> notifications = notificationRepository
                .findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
        long unreadCount = notificationRepository.countByUserIdAndReadFalse(user.getId());

        return NotificationListResponse.builder()
                .unreadCount(unreadCount)
                .notifications(notifications)
                .build();
    }

    @Transactional
    public NotificationResponse markAsRead(Long notificationId, String userEmail) {
        User user = findUserByEmail(userEmail);
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", notificationId));

        if (notification.getUser() == null || !notification.getUser().getId().equals(user.getId())) {
            throw new UnauthorizedAccessException("You are not authorized to access this notification");
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notification = notificationRepository.save(notification);
            log.debug("Marked notification {} as read for user {}", notificationId, user.getEmail());
        }

        return toResponse(notification);
    }

    private NotificationResponse toResponse(Notification notification) {
        Complaint complaint = notification.getComplaint();
        return NotificationResponse.builder()
                .id(notification.getId())
                .complaintId(complaint != null ? complaint.getId() : null)
                .complaintTrackingNo(complaint != null ? complaint.getTrackingNo() : null)
                .message(notification.getMessage())
                .read(notification.isRead())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    private User findUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Authenticated user email is required");
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalized));
    }
}
