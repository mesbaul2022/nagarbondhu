package com.nagarbondhu.unit;

import com.nagarbondhu.dto.request.StatusUpdateRequest;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.ComplaintHistory;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.exception.UnauthorizedAccessException;
import com.nagarbondhu.pattern.adapter.NotificationDispatcher;
import com.nagarbondhu.repository.ComplaintHistoryRepository;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import com.nagarbondhu.repository.UserRepository;
import com.nagarbondhu.service.ComplaintServiceImpl;
import com.nagarbondhu.service.MaintenanceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintenanceServiceTest {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Mock
    private MaintenanceTeamRepository maintenanceTeamRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ComplaintServiceImpl complaintService;

    @Mock
    private NotificationDispatcher notificationDispatcher;

    @InjectMocks
    private MaintenanceService maintenanceService;

    @Test
    void updateComplaintStatus_assignedSellerTransitionsPendingToInProgressAndResolved() {
        User reporter = User.builder()
                .id(4L)
                .name("Citizen Reporter")
                .email("resident@nagarbondhu.gov.bd")
                .build();
        User assignedSeller = User.builder()
                .id(2L)
                .name("Drainage Lead")
                .email("drainage.staff@nagarbondhu.gov.bd")
                .build();

        MaintenanceTeam team = MaintenanceTeam.builder()
                .id(20L)
                .teamName("Drainage Rapid Unit")
                .category(ComplaintCategory.WATERLOGGING)
                .active(true)
                .members(Set.of(assignedSeller))
                .build();

        Complaint complaint = Complaint.builder()
                .id(10L)
                .trackingNo("NB-2026-00010")
                .title("Drain blockage")
                .status(ComplaintStatus.PENDING)
                .reporter(reporter)
                .assignedTeam(team)
                .history(new ArrayList<>())
                .build();

        when(complaintRepository.findById(10L)).thenReturn(Optional.of(complaint));
        when(userRepository.findByEmail("drainage.staff@nagarbondhu.gov.bd")).thenReturn(Optional.of(assignedSeller));
        when(complaintRepository.save(complaint)).thenReturn(complaint);
        when(complaintHistoryRepository.save(any(ComplaintHistory.class))).thenAnswer(inv -> inv.getArgument(0));
        when(complaintService.toResponse(complaint)).thenAnswer(inv -> ComplaintResponse.builder()
                .id(complaint.getId())
                .trackingNo(complaint.getTrackingNo())
                .status(complaint.getStatus())
                .resolvedAt(complaint.getResolvedAt())
                .build());

        ComplaintResponse inProgressRes = maintenanceService.updateComplaintStatus(
                10L,
                StatusUpdateRequest.builder()
                        .status(ComplaintStatus.IN_PROGRESS)
                        .remarks("Crew started clearing drain")
                        .build(),
                "drainage.staff@nagarbondhu.gov.bd");

        assertEquals(ComplaintStatus.IN_PROGRESS, inProgressRes.getStatus());
        assertNull(complaint.getResolvedAt());

        ComplaintResponse resolvedRes = maintenanceService.updateComplaintStatus(
                10L,
                StatusUpdateRequest.builder()
                        .status(ComplaintStatus.RESOLVED)
                        .remarks("Drain cleared completely")
                        .build(),
                "drainage.staff@nagarbondhu.gov.bd");

        assertEquals(ComplaintStatus.RESOLVED, resolvedRes.getStatus());
        assertNotNull(complaint.getResolvedAt());

        verify(complaintHistoryRepository, times(2)).save(any(ComplaintHistory.class));
        verify(notificationDispatcher).dispatch(eq(reporter), eq(complaint), contains("from PENDING to IN_PROGRESS"));
        verify(notificationDispatcher).dispatch(eq(reporter), eq(complaint), contains("from IN_PROGRESS to RESOLVED"));
    }

    @Test
    void updateComplaintStatus_unassignedSellerThrowsUnauthorizedAccessException() {
        User assignedSeller = User.builder()
                .id(2L)
                .name("Drainage Lead")
                .email("drainage.staff@nagarbondhu.gov.bd")
                .build();
        User unassignedSeller = User.builder()
                .id(3L)
                .name("Road Lead")
                .email("road.staff@nagarbondhu.gov.bd")
                .build();

        MaintenanceTeam assignedTeam = MaintenanceTeam.builder()
                .id(20L)
                .teamName("Drainage Rapid Unit")
                .members(Set.of(assignedSeller))
                .build();

        Complaint complaint = Complaint.builder()
                .id(10L)
                .trackingNo("NB-2026-00010")
                .status(ComplaintStatus.PENDING)
                .assignedTeam(assignedTeam)
                .build();

        when(complaintRepository.findById(10L)).thenReturn(Optional.of(complaint));
        when(userRepository.findByEmail("road.staff@nagarbondhu.gov.bd")).thenReturn(Optional.of(unassignedSeller));

        StatusUpdateRequest request = StatusUpdateRequest.builder()
                .status(ComplaintStatus.IN_PROGRESS)
                .remarks("Unauthorized attempt")
                .build();

        assertThrows(
                UnauthorizedAccessException.class,
                () -> maintenanceService.updateComplaintStatus(10L, request, "road.staff@nagarbondhu.gov.bd")
        );

        verify(complaintRepository, never()).save(any());
        verifyNoInteractions(complaintHistoryRepository, notificationDispatcher);
    }
}
