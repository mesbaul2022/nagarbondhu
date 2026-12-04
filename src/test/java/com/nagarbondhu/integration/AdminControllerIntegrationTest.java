package com.nagarbondhu.integration;

import com.nagarbondhu.dto.request.AssignTeamRequest;
import com.nagarbondhu.dto.request.CreateComplaintRequest;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.pattern.factory.ComplaintFactory;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import com.nagarbondhu.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private MaintenanceTeamRepository maintenanceTeamRepository;

    @Autowired
    private ComplaintFactory complaintFactory;

    @Test
    void adminAssignsComplaintAndFetchesDashboard_returns200Ok() throws Exception {
        String adminToken = obtainJwt("admin@nagarbondhu.gov.bd", "Admin@123");

        User resident = userRepository.findByEmail("resident@nagarbondhu.gov.bd").orElseThrow();
        CreateComplaintRequest createReq = CreateComplaintRequest.builder()
                .title("Integration Waterlogging near Mirpur 10")
                .description("Storm drain blocked causing road flooding.")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Mirpur 10 Circle")
                .wardNo("Ward-14")
                .priority(ComplaintPriority.HIGH)
                .build();
        Complaint savedComplaint = complaintRepository.save(complaintFactory.createComplaint(createReq, resident));

        MaintenanceTeam drainageTeam = maintenanceTeamRepository.findAllByOrderByIdAsc().stream()
                .filter(team -> "Drainage Rapid Unit".equals(team.getTeamName()))
                .findFirst()
                .orElseThrow();

        AssignTeamRequest assignRequest = AssignTeamRequest.builder()
                .teamId(drainageTeam.getId())
                .remarks("Assigned during AdminControllerIntegrationTest")
                .build();

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/assign", savedComplaint.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedTeamId").value(drainageTeam.getId()))
                .andExpect(jsonPath("$.assignedTeamName").value("Drainage Rapid Unit"));

        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalComplaints", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totalTeams", greaterThanOrEqualTo(3)));
    }

    @Test
    void buyerAccessingAdminDashboard_returns403Forbidden() throws Exception {
        String buyerToken = obtainJwt("resident@nagarbondhu.gov.bd", "Resident@123");

        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isForbidden());
    }
}
