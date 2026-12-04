package com.nagarbondhu.repository;

import com.nagarbondhu.entity.Notification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @EntityGraph(attributePaths = "complaint")
    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndReadFalse(Long userId);

    long countByComplaintId(Long complaintId);

    Optional<Notification> findTopByComplaintIdOrderByCreatedAtDescIdDesc(Long complaintId);
}
