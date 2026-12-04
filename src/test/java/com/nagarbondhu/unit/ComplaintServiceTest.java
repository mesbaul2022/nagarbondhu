package com.nagarbondhu.unit;

import com.nagarbondhu.config.ComplaintMetricsRecorder;
import com.nagarbondhu.dto.request.CreateComplaintRequest;
import com.nagarbondhu.dto.request.ReopenRequest;
import com.nagarbondhu.dto.request.UpdateComplaintRequest;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.dto.response.TrackingResponse;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.ComplaintHistory;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.exception.ResourceNotFoundException;
import com.nagarbondhu.pattern.factory.ComplaintFactory;
import com.nagarbondhu.repository.ComplaintHistoryRepository;
import com.nagarbondhu.repository.ComplaintImageRepository;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.FeedbackRepository;
import com.nagarbondhu.repository.NotificationRepository;
import com.nagarbondhu.repository.UserRepository;
import com.nagarbondhu.service.ComplaintServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplaintServiceTest {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Mock
    private ComplaintImageRepository complaintImageRepository;

    @Mock
    private FeedbackRepository feedbackRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private ComplaintFactory complaintFactory;

    @Mock
    private ComplaintMetricsRecorder metricsRecorder;

    @InjectMocks
    private ComplaintServiceImpl complaintService;

    @Test
    void createComplaint_usesFactoryAndLogsInitialHistory() {
        User reporter = User.builder()
                .id(4L)
                .name("Citizen Reporter")
                .email("resident@nagarbondhu.gov.bd")
                .build();

        CreateComplaintRequest request = CreateComplaintRequest.builder()
                .title("Waterlogging on Road 5")
                .description("Heavy rainwater blocked main lane")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Road 5, Dhanmondi")
                .wardNo("Ward 15")
                .build();

        Complaint builtComplaint = Complaint.builder()
                .trackingNo("NB-2026-00001")
                .title("Waterlogging on Road 5")
                .description("Heavy rainwater blocked main lane")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Road 5, Dhanmondi")
                .wardNo("Ward 15")
                .status(ComplaintStatus.PENDING)
                .priority(ComplaintPriority.HIGH)
                .reporter(reporter)
                .images(new ArrayList<>())
                .history(new ArrayList<>())
                .build();

        when(userRepository.findByEmail("resident@nagarbondhu.gov.bd")).thenReturn(Optional.of(reporter));
        when(complaintFactory.createComplaint(request, reporter)).thenReturn(builtComplaint);
        when(complaintRepository.save(builtComplaint)).thenAnswer(invocation -> {
            Complaint saved = invocation.getArgument(0);
            saved.setId(100L);
            saved.setCreatedAt(LocalDateTime.now());
            saved.setUpdatedAt(LocalDateTime.now());
            return saved;
        });
        when(complaintHistoryRepository.save(any(ComplaintHistory.class))).thenAnswer(invocation -> {
            ComplaintHistory history = invocation.getArgument(0);
            history.setId(200L);
            history.setChangedAt(LocalDateTime.now());
            return history;
        });

        ComplaintResponse response = complaintService.createComplaint(request, "  Resident@NagarBondhu.gov.bd ");

        verify(complaintFactory).createComplaint(request, reporter);
        verify(complaintRepository).save(builtComplaint);

        ArgumentCaptor<ComplaintHistory> historyCaptor = ArgumentCaptor.forClass(ComplaintHistory.class);
        verify(complaintHistoryRepository).save(historyCaptor.capture());
        ComplaintHistory persistedHistory = historyCaptor.getValue();

        assertNull(persistedHistory.getOldStatus());
        assertEquals(ComplaintStatus.PENDING, persistedHistory.getNewStatus());
        assertEquals(reporter, persistedHistory.getUpdatedBy());
        assertEquals(builtComplaint, persistedHistory.getComplaint());

        assertNotNull(response);
        assertEquals(100L, response.getId());
        assertEquals("NB-2026-00001", response.getTrackingNo());
        assertEquals(ComplaintStatus.PENDING, response.getStatus());
        assertEquals(ComplaintPriority.HIGH, response.getPriority());
        assertEquals("Waterlogging", response.getCategoryDisplayName());
        assertEquals(1, response.getHistory().size());
        assertEquals(ComplaintStatus.PENDING, response.getHistory().get(0).getNewStatus());
    }

    @Test
    void trackComplaint_returnsTimelineForValidTrackingNo() {
        LocalDateTime now = LocalDateTime.now();
        User reporter = User.builder().id(4L).name("Citizen Reporter").email("resident@nagarbondhu.gov.bd").build();
        User staff = User.builder().id(2L).name("Drainage Lead").email("drainage.staff@nagarbondhu.gov.bd").build();
        MaintenanceTeam team = MaintenanceTeam.builder()
                .id(1L)
                .teamName("Drainage Rapid Unit")
                .zone("Zone A - Central")
                .contactPhone("+880-1700-000101")
                .build();

        ComplaintHistory firstEvent = ComplaintHistory.builder()
                .id(1L)
                .oldStatus(null)
                .newStatus(ComplaintStatus.PENDING)
                .remarks("Complaint submitted by resident")
                .updatedBy(reporter)
                .changedAt(now.minusHours(3))
                .build();

        ComplaintHistory secondEvent = ComplaintHistory.builder()
                .id(2L)
                .oldStatus(ComplaintStatus.PENDING)
                .newStatus(ComplaintStatus.IN_PROGRESS)
                .remarks("Crew dispatched to site")
                .updatedBy(staff)
                .changedAt(now.minusHours(1))
                .build();

        Complaint complaint = Complaint.builder()
                .id(101L)
                .trackingNo("NB-2026-00042")
                .title("Blocked Storm Drain")
                .description("Manhole clogged with debris")
                .category(ComplaintCategory.BLOCKED_DRAINAGE)
                .location("Mirpur Road 10")
                .wardNo("Ward 10")
                .status(ComplaintStatus.IN_PROGRESS)
                .priority(ComplaintPriority.HIGH)
                .reporter(reporter)
                .assignedTeam(team)
                .images(Collections.emptyList())
                .history(List.of(secondEvent, firstEvent))
                .createdAt(now.minusHours(3))
                .updatedAt(now.minusHours(1))
                .build();

        when(complaintRepository.findByTrackingNo("NB-2026-00042")).thenReturn(Optional.of(complaint));

        TrackingResponse tracking = complaintService.trackByTrackingNo("  NB-2026-00042 ");

        assertNotNull(tracking);
        assertEquals("NB-2026-00042", tracking.getTrackingNo());
        assertEquals(ComplaintStatus.IN_PROGRESS, tracking.getStatus());
        assertEquals("Blocked Drainage", tracking.getCategoryDisplayName());
        assertEquals("Drainage Rapid Unit", tracking.getAssignedTeamName());
        assertEquals("Zone A - Central", tracking.getAssignedTeamZone());
        assertEquals(2, tracking.getHistory().size());
        assertEquals(ComplaintStatus.PENDING, tracking.getHistory().get(0).getNewStatus());
        assertEquals(ComplaintStatus.IN_PROGRESS, tracking.getHistory().get(1).getNewStatus());
        assertEquals("Crew dispatched to site", tracking.getHistory().get(1).getRemarks());
    }

    @Test
    void getComplaintById_throwsNotFoundForUnknownId() {
        when(complaintRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> complaintService.getComplaintById(999L, "resident@nagarbondhu.gov.bd"));

        verify(complaintRepository).findById(999L);
        verifyNoInteractions(complaintFactory);
    }

    @Test
    void updateComplaint_updatesPendingComplaintForOwner() {
        User reporter = User.builder()
                .id(4L)
                .name("Citizen Reporter")
                .email("resident@nagarbondhu.gov.bd")
                .build();

        Complaint existing = Complaint.builder()
                .id(55L)
                .trackingNo("NB-2026-00055")
                .title("Initial Title")
                .description("Initial Description")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Old Location")
                .wardNo("Ward 5")
                .status(ComplaintStatus.PENDING)
                .priority(ComplaintPriority.HIGH)
                .reporter(reporter)
                .images(new ArrayList<>())
                .history(new ArrayList<>())
                .build();

        UpdateComplaintRequest request = UpdateComplaintRequest.builder()
                .title("  Updated Flooded Street  ")
                .description("  Knee-deep water blocking ambulance lane  ")
                .location("  Sector 7, Uttara  ")
                .wardNo("Ward 12")
                .build();

        when(complaintRepository.findById(55L)).thenReturn(Optional.of(existing));
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ComplaintResponse response = complaintService.updateComplaint(55L, request, "resident@nagarbondhu.gov.bd");

        assertNotNull(response);
        assertEquals("Updated Flooded Street", response.getTitle());
        assertEquals("Knee-deep water blocking ambulance lane", response.getDescription());
        assertEquals("Sector 7, Uttara", response.getLocation());
        assertEquals("Ward 12", response.getWardNo());
        assertEquals(ComplaintStatus.PENDING, response.getStatus());
        verify(complaintRepository).save(existing);
    }

    @Test
    void reopenComplaint_transitionsResolvedToReopened() {
        User reporter = User.builder()
                .id(4L)
                .name("Citizen Reporter")
                .email("resident@nagarbondhu.gov.bd")
                .build();

        Complaint resolvedComplaint = Complaint.builder()
                .id(77L)
                .trackingNo("NB-2026-00077")
                .title("Damaged Asphalt")
                .description("Deep pothole near school gate")
                .category(ComplaintCategory.DAMAGED_ROAD)
                .location("Banani Road 11")
                .status(ComplaintStatus.RESOLVED)
                .priority(ComplaintPriority.MEDIUM)
                .reporter(reporter)
                .resolvedAt(LocalDateTime.now().minusDays(1))
                .images(new ArrayList<>())
                .history(new ArrayList<>())
                .build();

        ReopenRequest request = ReopenRequest.builder()
                .reason("  Patch collapsed after overnight rain  ")
                .build();

        when(complaintRepository.findById(77L)).thenReturn(Optional.of(resolvedComplaint));
        when(userRepository.findByEmail("resident@nagarbondhu.gov.bd")).thenReturn(Optional.of(reporter));
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(complaintHistoryRepository.save(any(ComplaintHistory.class))).thenAnswer(invocation -> {
            ComplaintHistory history = invocation.getArgument(0);
            history.setId(301L);
            history.setChangedAt(LocalDateTime.now());
            return history;
        });

        ComplaintResponse response = complaintService.reopenComplaint(77L, request, "resident@nagarbondhu.gov.bd");

        assertNotNull(response);
        assertEquals(ComplaintStatus.REOPENED, response.getStatus());
        assertNull(response.getResolvedAt());
        assertTrue(Boolean.TRUE.equals(response.getReopened()));

        ArgumentCaptor<ComplaintHistory> historyCaptor = ArgumentCaptor.forClass(ComplaintHistory.class);
        verify(complaintHistoryRepository).save(historyCaptor.capture());
        ComplaintHistory loggedHistory = historyCaptor.getValue();

        assertEquals(ComplaintStatus.RESOLVED, loggedHistory.getOldStatus());
        assertEquals(ComplaintStatus.REOPENED, loggedHistory.getNewStatus());
        assertEquals("Patch collapsed after overnight rain", loggedHistory.getRemarks());
        assertEquals(reporter, loggedHistory.getUpdatedBy());
    }
}
