package com.nagarbondhu.integration;

import com.nagarbondhu.dto.request.CreateComplaintRequest;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.pattern.factory.ComplaintFactory;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import com.nagarbondhu.repository.NotificationRepository;
import com.nagarbondhu.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MaintenanceControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private MaintenanceTeamRepository maintenanceTeamRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ComplaintFactory complaintFactory;

    private Complaint createAssignedDrainageComplaint() {
        User resident = userRepository.findByEmail("resident@nagarbondhu.gov.bd").orElseThrow();
        MaintenanceTeam drainageTeam = maintenanceTeamRepository.findAllByOrderByIdAsc().stream()
                .filter(team -> "Drainage Rapid Unit".equals(team.getTeamName()))
                .findFirst()
                .orElseThrow();

        CreateComplaintRequest createReq = CreateComplaintRequest.builder()
                .title("Blocked Culvert near Farmgate")
                .description("Waterlogging caused by blocked storm drain.")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Farmgate Overbridge")
                .wardNo("Ward-12")
                .priority(ComplaintPriority.HIGH)
                .build();

        Complaint complaint = complaintFactory.createComplaint(createReq, resident);
        complaint.setAssignedTeam(drainageTeam);
        return complaintRepository.save(complaint);
    }

    @Test
    void assignedSellerUpdatesStatus_returns200AndCreatesNotificationInPostgres() throws Exception {
        Complaint complaint = createAssignedDrainageComplaint();
        long initialNotifCount = notificationRepository.countByComplaintId(complaint.getId());

        String assignedSellerToken = obtainJwt("drainage.staff@nagarbondhu.gov.bd", "Staff@123");
        String payload = """
                {"status":"IN_PROGRESS","remarks":"Team on site"}
                """;

        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaint.getId())
                        .header("Authorization", "Bearer " + assignedSellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(complaint.getId()))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        Complaint updated = complaintRepository.findById(complaint.getId()).orElseThrow();
        assertEquals(ComplaintStatus.IN_PROGRESS, updated.getStatus());

        long afterNotifCount = notificationRepository.countByComplaintId(complaint.getId());
        assertTrue(afterNotifCount > initialNotifCount,
                "Expected Notification to be persisted in PostgreSQL after status update");
    }

    @Test
    void unassignedSellerUpdatingStatus_returns403Forbidden() throws Exception {
        Complaint complaint = createAssignedDrainageComplaint();
        String unassignedSellerToken = obtainJwt("road.staff@nagarbondhu.gov.bd", "Staff@123");
        String payload = """
                {"status":"IN_PROGRESS","remarks":"Team on site"}
                """;

        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaint.getId())
                        .header("Authorization", "Bearer " + unassignedSellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }
}
