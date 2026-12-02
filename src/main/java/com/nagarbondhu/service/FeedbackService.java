package com.nagarbondhu.service;

import com.nagarbondhu.dto.request.FeedbackRequest;
import com.nagarbondhu.dto.response.FeedbackResponse;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.Feedback;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.exception.DuplicateResourceException;
import com.nagarbondhu.exception.InvalidOperationException;
import com.nagarbondhu.exception.ResourceNotFoundException;
import com.nagarbondhu.exception.UnauthorizedAccessException;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.FeedbackRepository;
import com.nagarbondhu.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;

    @Transactional
    public FeedbackResponse submitFeedback(FeedbackRequest request, String buyerEmail) {
        Complaint complaint = complaintRepository.findById(request.getComplaintId())
                .orElseThrow(() -> new ResourceNotFoundException("Complaint", "id", request.getComplaintId()));
        User buyer = findUserByEmail(buyerEmail);

        if (!isReporter(complaint, buyer)) {
            throw new UnauthorizedAccessException("You can only submit feedback for your own complaints");
        }
        if (complaint.getStatus() != ComplaintStatus.RESOLVED) {
            throw new InvalidOperationException(
                    "Feedback can only be submitted for RESOLVED complaints (current status: "
                            + complaint.getStatus() + ")");
        }
        if (feedbackRepository.existsByComplaintId(complaint.getId())) {
            throw new DuplicateResourceException(
                    "Feedback has already been submitted for complaint id: " + complaint.getId());
        }

        boolean resolvedConfirmed = request.getIssueResolvedConfirmed() == null
                || request.getIssueResolvedConfirmed();
        String comment = request.getComment() != null && !request.getComment().isBlank()
                ? request.getComment().trim()
                : null;

        Feedback feedback = Feedback.builder()
                .complaint(complaint)
                .user(buyer)
                .rating(request.getRating())
                .comment(comment)
                .issueResolvedConfirmed(resolvedConfirmed)
                .build();

        Feedback saved = feedbackRepository.save(feedback);
        log.info("Submitted {}-star feedback for complaint {} by {}",
                saved.getRating(), complaint.getTrackingNo(), buyer.getEmail());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public FeedbackResponse getFeedbackByComplaintId(Long complaintId) {
        Feedback feedback = feedbackRepository.findByComplaintId(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback", "complaintId", complaintId));
        return toResponse(feedback);
    }

    public FeedbackResponse toResponse(Feedback feedback) {
        Complaint complaint = feedback.getComplaint();
        User user = feedback.getUser();

        return FeedbackResponse.builder()
                .id(feedback.getId())
                .complaintId(complaint != null ? complaint.getId() : null)
                .trackingNo(complaint != null ? complaint.getTrackingNo() : null)
                .userId(user != null ? user.getId() : null)
                .userName(user != null ? user.getName() : null)
                .rating(feedback.getRating())
                .comment(feedback.getComment())
                .issueResolvedConfirmed(feedback.isIssueResolvedConfirmed())
                .createdAt(feedback.getCreatedAt())
                .build();
    }

    private User findUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Authenticated user email is required");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }

    private boolean isReporter(Complaint complaint, User user) {
        if (complaint.getReporter() == null || user == null) {
            return false;
        }
        if (complaint.getReporter().getId() != null && user.getId() != null) {
            return complaint.getReporter().getId().equals(user.getId());
        }
        return complaint.getReporter().getEmail() != null
                && complaint.getReporter().getEmail().equalsIgnoreCase(user.getEmail());
    }
}
