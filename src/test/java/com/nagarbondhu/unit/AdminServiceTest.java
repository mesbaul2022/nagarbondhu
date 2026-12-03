package com.nagarbondhu.unit;

import com.nagarbondhu.dto.request.AssignTeamRequest;
import com.nagarbondhu.dto.request.PriorityUpdateRequest;
import com.nagarbondhu.dto.response.AdminDashboardResponse;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.ComplaintHistory;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.pattern.adapter.NotificationDispatcher;
import com.nagarbondhu.repository.ComplaintHistoryRepository;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import com.nagarbondhu.repository.UserRepository;
import com.nagarbondhu.service.AdminService;
import com.nagarbondhu.service.ComplaintServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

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
    private AdminService adminService;

    @Test
    void assignTeam_assignsTeamLogsHistoryAndDispatchesNotifications() {
        User reporter = User.builder()
                .id(4L)
                .name("Citizen Reporter")
                .email("resident@nagarbondhu.gov.bd")
                .build();
        User admin = User.builder()
                .id(1L)
                .name("System Administrator")
                .email("admin@nagarbondhu.gov.bd")
                .build();
        User staffMember = User.builder()
                .id(2L)
                .name("Drainage Lead")
                .email("drainage.staff@nagarbondhu.gov.bd")
                .build();

        MaintenanceTeam team = MaintenanceTeam.builder()
                .id(20L)
                .teamName("Drainage Rapid Unit")
                .category(ComplaintCategory.WATERLOGGING)
                .active(true)
                .members(Set.of(staffMember))
                .build();

        Complaint complaint = Complaint.builder()
                .id(10L)
                .trackingNo("NB-2026-00001")
                .title("Waterlogging at Mirpur 10")
                .description("Blocked storm drain")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Mirpur 10")
                .status(ComplaintStatus.PENDING)
                .priority(ComplaintPriority.HIGH)
                .reporter(reporter)
                .history(new ArrayList<>())
                .build();

        AssignTeamRequest request = AssignTeamRequest.builder()
                .teamId(20L)
                .remarks("Urgent dispatch")
                .build();

        ComplaintResponse expectedResponse = ComplaintResponse.builder()
                .id(10L)
                .trackingNo("NB-2026-00001")
                .assignedTeamId(20L)
                .assignedTeamName("Drainage Rapid Unit")
                .build();

        when(complaintRepository.findById(10L)).thenReturn(Optional.of(complaint));
        when(maintenanceTeamRepository.findWithMembersById(20L)).thenReturn(Optional.of(team));
        when(userRepository.findByEmail("admin@nagarbondhu.gov.bd")).thenReturn(Optional.of(admin));
        when(complaintRepository.save(complaint)).thenReturn(complaint);
        when(complaintHistoryRepository.save(any(ComplaintHistory.class))).thenAnswer(inv -> inv.getArgument(0));
        when(complaintService.toResponse(complaint)).thenReturn(expectedResponse);

        ComplaintResponse result = adminService.assignTeam(10L, request, "admin@nagarbondhu.gov.bd");

        assertNotNull(result);
        assertEquals(20L, result.getAssignedTeamId());
        assertEquals("Drainage Rapid Unit", complaint.getAssignedTeam().getTeamName());

        ArgumentCaptor<ComplaintHistory> historyCaptor = ArgumentCaptor.forClass(ComplaintHistory.class);
        verify(complaintHistoryRepository).save(historyCaptor.capture());
        assertEquals("Urgent dispatch", historyCaptor.getValue().getRemarks());
        assertEquals(ComplaintStatus.PENDING, historyCaptor.getValue().getNewStatus());
        assertEquals(admin, historyCaptor.getValue().getUpdatedBy());

        verify(notificationDispatcher).dispatch(eq(staffMember), eq(complaint), contains("Drainage Rapid Unit"));
        verify(notificationDispatcher).dispatch(eq(reporter), eq(complaint), contains("Drainage Rapid Unit"));
    }

    @Test
    void updatePriority_updatesComplaintPriorityAndLogsHistory() {
        User admin = User.builder()
                .id(1L)
                .name("System Administrator")
                .email("admin@nagarbondhu.gov.bd")
                .build();

        Complaint complaint = Complaint.builder()
                .id(10L)
                .trackingNo("NB-2026-00002")
                .title("Broken streetlight")
                .category(ComplaintCategory.BROKEN_STREETLIGHT)
                .location("Road 7")
                .status(ComplaintStatus.PENDING)
                .priority(ComplaintPriority.LOW)
                .history(new ArrayList<>())
                .build();

        PriorityUpdateRequest request = PriorityUpdateRequest.builder()
                .priority(ComplaintPriority.CRITICAL)
                .remarks("Safety hazard near school")
                .build();

        ComplaintResponse expectedResponse = ComplaintResponse.builder()
                .id(10L)
                .trackingNo("NB-2026-00002")
                .priority(ComplaintPriority.CRITICAL)
                .build();

        when(complaintRepository.findById(10L)).thenReturn(Optional.of(complaint));
        when(userRepository.findByEmail("admin@nagarbondhu.gov.bd")).thenReturn(Optional.of(admin));
        when(complaintRepository.save(complaint)).thenReturn(complaint);
        when(complaintHistoryRepository.save(any(ComplaintHistory.class))).thenAnswer(inv -> inv.getArgument(0));
        when(complaintService.toResponse(complaint)).thenReturn(expectedResponse);

        ComplaintResponse result = adminService.updatePriority(10L, request, "admin@nagarbondhu.gov.bd");

        assertEquals(ComplaintPriority.CRITICAL, complaint.getPriority());
        assertEquals(ComplaintPriority.CRITICAL, result.getPriority());
        verify(complaintRepository).save(complaint);
        verify(complaintHistoryRepository).save(any(ComplaintHistory.class));
    }

    @Test
    void getDashboard_computesTotalPendingInProgressAndResolvedCounts() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 3, 12, 0);

        MaintenanceTeam drainageTeam = MaintenanceTeam.builder()
                .id(1L)
                .teamName("Drainage Rapid Unit")
                .category(ComplaintCategory.WATERLOGGING)
                .build();
        MaintenanceTeam roadTeam = MaintenanceTeam.builder()
                .id(2L)
                .teamName("Road Repair Squad")
                .category(ComplaintCategory.DAMAGED_ROAD)
                .build();

        List<Complaint> complaints = List.of(
                Complaint.builder()
                        .id(1L)
                        .category(ComplaintCategory.WATERLOGGING)
                        .status(ComplaintStatus.PENDING)
                        .wardNo("Ward 14")
                        .createdAt(now.minusHours(5))
                        .build(),
                Complaint.builder()
                        .id(2L)
                        .category(ComplaintCategory.WATERLOGGING)
                        .status(ComplaintStatus.PENDING)
                        .wardNo("Ward 14")
                        .createdAt(now.minusHours(4))
                        .build(),
                Complaint.builder()
                        .id(3L)
                        .category(ComplaintCategory.DAMAGED_ROAD)
                        .status(ComplaintStatus.IN_PROGRESS)
                        .wardNo("Ward 10")
                        .assignedTeam(roadTeam)
                        .createdAt(now.minusHours(3))
                        .build(),
                Complaint.builder()
                        .id(4L)
                        .category(ComplaintCategory.WATERLOGGING)
                        .status(ComplaintStatus.RESOLVED)
                        .wardNo("Ward 14")
                        .assignedTeam(drainageTeam)
                        .createdAt(now.minusHours(6))
                        .resolvedAt(now.minusHours(2))
                        .build(),
                Complaint.builder()
                        .id(5L)
                        .category(ComplaintCategory.DAMAGED_ROAD)
                        .status(ComplaintStatus.RESOLVED)
                        .wardNo("Ward 10")
                        .assignedTeam(roadTeam)
                        .createdAt(now.minusHours(8))
                        .resolvedAt(now)
                        .build()
        );

        when(complaintRepository.findAllByOrderByCreatedAtDesc()).thenReturn(complaints);
        when(maintenanceTeamRepository.findAllByOrderByIdAsc()).thenReturn(List.of(drainageTeam, roadTeam));

        AdminDashboardResponse dashboard = adminService.getDashboard();

        assertEquals(5L, dashboard.getTotalComplaints());
        assertEquals(2L, dashboard.getPendingComplaints());
        assertEquals(1L, dashboard.getInProgressComplaints());
        assertEquals(2L, dashboard.getResolvedComplaints());
        assertEquals(0L, dashboard.getReopenedComplaints());
        assertEquals(2L, dashboard.getTotalTeams());
        assertEquals(3L, dashboard.getComplaintsByCategory().get("WATERLOGGING"));
        assertEquals(2L, dashboard.getComplaintsByCategory().get("DAMAGED_ROAD"));
        assertEquals(6.0, dashboard.getAverageResolutionHours());
        assertTrue(dashboard.getTopAffectedAreas().get(0).getArea().equals("Ward 14"));
    }
}
