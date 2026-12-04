package com.nagarbondhu.service;

import com.nagarbondhu.config.ComplaintMetricsRecorder;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.ComplaintHistory;
import com.nagarbondhu.entity.ComplaintImage;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.entity.enums.ImageType;
import com.nagarbondhu.exception.InvalidOperationException;
import com.nagarbondhu.exception.ResourceNotFoundException;
import com.nagarbondhu.exception.UnauthorizedAccessException;
import com.nagarbondhu.pattern.adapter.NotificationDispatcher;
import com.nagarbondhu.repository.ComplaintHistoryRepository;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import com.nagarbondhu.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class MaintenanceService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository complaintHistoryRepository;
    private final MaintenanceTeamRepository maintenanceTeamRepository;
    private final UserRepository userRepository;
    private final ComplaintServiceImpl complaintService;
    private final NotificationDispatcher notificationDispatcher;
    private final ComplaintMetricsRecorder metricsRecorder;

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getAssignedComplaints(String sellerEmail) {
        User seller = findUserByEmail(sellerEmail);
        List<MaintenanceTeam> teams = maintenanceTeamRepository.findByMembersId(seller.getId());
        if (teams == null || teams.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> teamIds = teams.stream()
                .map(MaintenanceTeam::getId)
                .toList();
        return complaintRepository.findByAssignedTeamIdInOrderByCreatedAtDesc(teamIds).stream()
                .map(complaintService::toResponse)
                .toList();
    }

    @Transactional
    public ComplaintResponse updateComplaintStatus(
            Long complaintId,
            ComplaintStatus newStatus,
            String rawRemarks,
            String sellerEmail) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Target status is required");
        }
        Complaint complaint = findComplaintById(complaintId);
        User seller = findUserByEmail(sellerEmail);

        verifyAssignedTeamMembership(complaint, seller);

        ComplaintStatus oldStatus = complaint.getStatus();
        validateStatusTransition(oldStatus, newStatus);

        complaint.setStatus(newStatus);
        if (newStatus == ComplaintStatus.RESOLVED) {
            complaint.setResolvedAt(LocalDateTime.now());
        } else if (newStatus == ComplaintStatus.IN_PROGRESS) {
            complaint.setResolvedAt(null);
        }

        Complaint savedComplaint = complaintRepository.save(complaint);

        String remarks = rawRemarks != null && !rawRemarks.isBlank()
                ? rawRemarks.trim()
                : "Status updated from " + oldStatus + " to " + newStatus + " by maintenance staff";

        ComplaintHistory history = ComplaintHistory.builder()
                .complaint(savedComplaint)
                .updatedBy(seller)
                .oldStatus(oldStatus)
                .newStatus(newStatus)
                .remarks(remarks)
                .build();
        ComplaintHistory savedHistory = complaintHistoryRepository.save(history);
        ComplaintHistory effectiveHistory = savedHistory != null ? savedHistory : history;
        if (savedComplaint.getHistory() != null) {
            savedComplaint.getHistory().add(effectiveHistory);
        }

        notificationDispatcher.dispatch(
                savedComplaint.getReporter(),
                savedComplaint,
                "Complaint " + savedComplaint.getTrackingNo()
                        + " status updated from " + oldStatus + " to " + newStatus + "."
        );

        if (newStatus == ComplaintStatus.RESOLVED) {
            String teamName = savedComplaint.getAssignedTeam() != null
                    ? savedComplaint.getAssignedTeam().getTeamName()
                    : "UNASSIGNED";
            metricsRecorder.recordComplaintResolved(teamName);
        }

        log.info("Maintenance user {} updated complaint {} status from {} to {}",
                seller.getEmail(), savedComplaint.getTrackingNo(), oldStatus, newStatus);
        return complaintService.toResponse(savedComplaint);
    }

    @Transactional
    public ComplaintResponse uploadCompletionImage(Long complaintId, MultipartFile file, String sellerEmail) {
        Complaint complaint = findComplaintById(complaintId);
        User seller = findUserByEmail(sellerEmail);

        verifyAssignedTeamMembership(complaint, seller);

        ComplaintImage savedImage = complaintService.attachImage(complaint, file, ImageType.COMPLETION);
        log.info("Maintenance user {} uploaded completion image {} for complaint {}",
                seller.getEmail(), savedImage.getImageUrl(), complaint.getTrackingNo());
        return complaintService.toResponse(complaint);
    }

    private void verifyAssignedTeamMembership(Complaint complaint, User seller) {
        MaintenanceTeam assignedTeam = complaint.getAssignedTeam();
        boolean isMember = assignedTeam != null
                && assignedTeam.getMembers() != null
                && assignedTeam.getMembers().stream()
                .anyMatch(member -> member.getId() != null && member.getId().equals(seller.getId()));

        if (!isMember) {
            throw new UnauthorizedAccessException(
                    "You are not a member of the maintenance team assigned to this complaint");
        }
    }

    private void validateStatusTransition(ComplaintStatus currentStatus, ComplaintStatus targetStatus) {
        boolean valid = switch (currentStatus) {
            case PENDING, REOPENED -> targetStatus == ComplaintStatus.IN_PROGRESS;
            case IN_PROGRESS -> targetStatus == ComplaintStatus.RESOLVED;
            case RESOLVED -> false;
        };
        if (!valid) {
            throw new InvalidOperationException(
                    "Invalid status transition from " + currentStatus + " to " + targetStatus);
        }
    }

    private Complaint findComplaintById(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint", "id", id));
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
