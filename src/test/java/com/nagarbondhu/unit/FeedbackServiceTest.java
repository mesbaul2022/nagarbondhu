package com.nagarbondhu.unit;

import com.nagarbondhu.dto.request.FeedbackRequest;
import com.nagarbondhu.dto.response.FeedbackResponse;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.Feedback;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.exception.InvalidOperationException;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.FeedbackRepository;
import com.nagarbondhu.repository.UserRepository;
import com.nagarbondhu.service.FeedbackService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceTest {

    @Mock
    private FeedbackRepository feedbackRepository;

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FeedbackService feedbackService;

    @Test
    void submitFeedback_ownerRatesResolvedComplaint_succeeds() {
        User owner = User.builder()
                .id(4L)
                .name("Citizen Reporter")
                .email("resident@nagarbondhu.gov.bd")
                .build();

        Complaint resolvedComplaint = Complaint.builder()
                .id(10L)
                .trackingNo("NB-2026-00025")
                .status(ComplaintStatus.RESOLVED)
                .reporter(owner)
                .build();

        FeedbackRequest request = FeedbackRequest.builder()
                .complaintId(10L)
                .rating(5)
                .comment("Quick and clean repair!")
                .issueResolvedConfirmed(true)
                .build();

        when(complaintRepository.findById(10L)).thenReturn(Optional.of(resolvedComplaint));
        when(userRepository.findByEmail("resident@nagarbondhu.gov.bd")).thenReturn(Optional.of(owner));
        when(feedbackRepository.existsByComplaintId(10L)).thenReturn(false);
        when(feedbackRepository.save(any(Feedback.class))).thenAnswer(inv -> {
            Feedback f = inv.getArgument(0);
            f.setId(99L);
            f.setCreatedAt(LocalDateTime.now());
            return f;
        });

        FeedbackResponse response = feedbackService.submitFeedback(request, "resident@nagarbondhu.gov.bd");

        assertNotNull(response);
        assertEquals(99L, response.getId());
        assertEquals(10L, response.getComplaintId());
        assertEquals("NB-2026-00025", response.getTrackingNo());
        assertEquals(5, response.getRating());
        assertEquals("Quick and clean repair!", response.getComment());
        assertTrue(response.isIssueResolvedConfirmed());

        verify(feedbackRepository).save(any(Feedback.class));
    }

    @Test
    void submitFeedback_pendingComplaint_throwsInvalidOperationException() {
        User owner = User.builder()
                .id(4L)
                .name("Citizen Reporter")
                .email("resident@nagarbondhu.gov.bd")
                .build();

        Complaint pendingComplaint = Complaint.builder()
                .id(10L)
                .trackingNo("NB-2026-00026")
                .status(ComplaintStatus.PENDING)
                .reporter(owner)
                .build();

        FeedbackRequest request = FeedbackRequest.builder()
                .complaintId(10L)
                .rating(4)
                .comment("Too early")
                .build();

        when(complaintRepository.findById(10L)).thenReturn(Optional.of(pendingComplaint));
        when(userRepository.findByEmail("resident@nagarbondhu.gov.bd")).thenReturn(Optional.of(owner));

        assertThrows(
                InvalidOperationException.class,
                () -> feedbackService.submitFeedback(request, "resident@nagarbondhu.gov.bd")
        );

        verify(feedbackRepository, never()).save(any());
    }
}
