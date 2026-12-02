package com.nagarbondhu;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nagarbondhu.dto.request.AssignTeamRequest;
import com.nagarbondhu.dto.request.CreateComplaintRequest;
import com.nagarbondhu.dto.request.LoginRequest;
import com.nagarbondhu.dto.request.MaintenanceTeamRequest;
import com.nagarbondhu.dto.request.PriorityUpdateRequest;
import com.nagarbondhu.dto.request.StatusUpdateRequest;
import com.nagarbondhu.entity.Role;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.entity.enums.RoleName;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import com.nagarbondhu.repository.RoleRepository;
import com.nagarbondhu.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashSet;
import java.util.Set;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase4AdminMaintenanceFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private MaintenanceTeamRepository maintenanceTeamRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String loginAndGetToken(String email, String password) throws Exception {
        LoginRequest loginRequest = new LoginRequest(email, password);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    @Test
    void fullAdminTeamAndMaintenanceWorkflow() throws Exception {
        String adminToken = loginAndGetToken("admin@nagarbondhu.gov.bd", "Admin@123");
        String residentToken = loginAndGetToken("resident@nagarbondhu.gov.bd", "Resident@123");
        String drainageStaffToken = loginAndGetToken("drainage.staff@nagarbondhu.gov.bd", "Staff@123");
        String roadStaffToken = loginAndGetToken("road.staff@nagarbondhu.gov.bd", "Staff@123");

        User drainageStaff = userRepository.findByEmail("drainage.staff@nagarbondhu.gov.bd").orElseThrow();
        User resident = userRepository.findByEmail("resident@nagarbondhu.gov.bd").orElseThrow();

        // Create an extra SELLER user to verify team member add/remove
        Role sellerRole = roleRepository.findByName(RoleName.SELLER).orElseThrow();
        User extraSeller = userRepository.findByEmail("extra.seller@nagarbondhu.gov.bd")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Extra Seller")
                        .email("extra.seller@nagarbondhu.gov.bd")
                        .password(passwordEncoder.encode("Staff@123"))
                        .phone("+880-1700-000099")
                        .active(true)
                        .roles(new HashSet<>(Set.of(sellerRole)))
                        .build()));

        // 1. Test MaintenanceTeam Full CRUD + M:M member management
        MaintenanceTeamRequest createTeamReq = MaintenanceTeamRequest.builder()
                .teamName("Phase4 Test Squad")
                .category(ComplaintCategory.WATER_SUPPLY)
                .contactPhone("+880-1700-000888")
                .zone("Zone D - Test")
                .active(true)
                .build();

        MvcResult createdTeamResult = mockMvc.perform(post("/api/v1/teams")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createTeamReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.teamName").value("Phase4 Test Squad"))
                .andExpect(jsonPath("$.memberCount").value(0))
                .andReturn();

        long createdTeamId = objectMapper.readTree(createdTeamResult.getResponse().getContentAsString())
                .get("id").asLong();

        // Non-ADMIN cannot access /api/v1/teams or /api/v1/admin/**
        mockMvc.perform(get("/api/v1/teams")
                        .header("Authorization", "Bearer " + drainageStaffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());

        // Non-SELLER cannot access /api/v1/maintenance/**
        mockMvc.perform(get("/api/v1/maintenance/assigned")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/maintenance/assigned")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());

        // GET /api/v1/teams and GET /api/v1/teams/{id}
        mockMvc.perform(get("/api/v1/teams")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].teamName", hasItem("Phase4 Test Squad")));

        mockMvc.perform(get("/api/v1/teams/{id}", createdTeamId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zone").value("Zone D - Test"));

        // PUT /api/v1/teams/{id}
        MaintenanceTeamRequest updateTeamReq = MaintenanceTeamRequest.builder()
                .teamName("Phase4 Test Squad Updated")
                .category(ComplaintCategory.WATER_SUPPLY)
                .contactPhone("+880-1700-000889")
                .zone("Zone D - Updated")
                .active(true)
                .build();

        mockMvc.perform(put("/api/v1/teams/{id}", createdTeamId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateTeamReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamName").value("Phase4 Test Squad Updated"));

        // Reject adding BUYER as team member
        mockMvc.perform(post("/api/v1/teams/{id}/members/{userId}", createdTeamId, resident.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Add & remove SELLER member
        mockMvc.perform(post("/api/v1/teams/{id}/members/{userId}", createdTeamId, extraSeller.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(1));

        mockMvc.perform(delete("/api/v1/teams/{id}/members/{userId}", createdTeamId, extraSeller.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(0));

        // Delete unused team
        mockMvc.perform(delete("/api/v1/teams/{id}", createdTeamId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // 2. Resident creates a complaint
        CreateComplaintRequest complaintReq = CreateComplaintRequest.builder()
                .title("Severe waterlogging near Mirpur 10")
                .description("Knee-deep water blocking main intersection after rain.")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Mirpur 10 Roundabout")
                .wardNo("Ward-14")
                .priority(ComplaintPriority.HIGH)
                .build();

        MvcResult createdComplaintRes = mockMvc.perform(post("/api/v1/complaints")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(complaintReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();

        long complaintId = objectMapper.readTree(createdComplaintRes.getResponse().getContentAsString())
                .get("id").asLong();

        // 3. Admin filters complaints, updates priority, and assigns Drainage Rapid Unit
        mockMvc.perform(get("/api/v1/admin/complaints")
                        .param("status", "PENDING")
                        .param("category", "WATERLOGGING")
                        .param("wardNo", "Ward-14")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) complaintId)));

        mockMvc.perform(get("/api/v1/admin/complaints")
                        .param("category", "DAMAGED_ROAD")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        PriorityUpdateRequest priorityReq = PriorityUpdateRequest.builder()
                .priority(ComplaintPriority.CRITICAL)
                .remarks("Main arterial road affected")
                .build();

        mockMvc.perform(patch("/api/v1/admin/complaints/{id}/priority", complaintId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(priorityReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("CRITICAL"));

        long drainageTeamId = maintenanceTeamRepository.findAllByOrderByIdAsc().stream()
                .filter(t -> t.getTeamName().equals("Drainage Rapid Unit"))
                .findFirst()
                .orElseThrow()
                .getId();

        AssignTeamRequest assignReq = AssignTeamRequest.builder()
                .teamId(drainageTeamId)
                .remarks("Dispatching Drainage Rapid Unit")
                .build();

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/assign", complaintId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedTeamId").value(drainageTeamId))
                .andExpect(jsonPath("$.assignedTeamName").value("Drainage Rapid Unit"));

        // 4. Unassigned SELLER (road.staff) tries to update status or upload completion photo -> 403 Forbidden
        StatusUpdateRequest inProgressReq = StatusUpdateRequest.builder()
                .status(ComplaintStatus.IN_PROGRESS)
                .remarks("Trying unauthorized update")
                .build();

        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaintId)
                        .header("Authorization", "Bearer " + roadStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inProgressReq)))
                .andExpect(status().isForbidden());

        MockMultipartFile unauthorizedPhoto = new MockMultipartFile(
                "file", "proof.png", "image/png", "fake-image-bytes".getBytes());

        mockMvc.perform(multipart("/api/v1/maintenance/complaints/{id}/completion-image", complaintId)
                        .file(unauthorizedPhoto)
                        .header("Authorization", "Bearer " + roadStaffToken))
                .andExpect(status().isForbidden());

        // 5. Assigned SELLER (drainage.staff) sees complaint in /assigned
        mockMvc.perform(get("/api/v1/maintenance/assigned")
                        .header("Authorization", "Bearer " + drainageStaffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) complaintId)));

        // Assigned SELLER cannot skip PENDING -> RESOLVED (409 Conflict)
        StatusUpdateRequest invalidJumpReq = StatusUpdateRequest.builder()
                .status(ComplaintStatus.RESOLVED)
                .remarks("Skipping in-progress")
                .build();

        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaintId)
                        .header("Authorization", "Bearer " + drainageStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidJumpReq)))
                .andExpect(status().isConflict());

        // Assigned SELLER transitions PENDING -> IN_PROGRESS
        StatusUpdateRequest startWorkReq = StatusUpdateRequest.builder()
                .status(ComplaintStatus.IN_PROGRESS)
                .remarks("Crew arrived and clearing storm drains")
                .build();

        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaintId)
                        .header("Authorization", "Bearer " + drainageStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(startWorkReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // Assigned SELLER uploads COMPLETION proof image
        MockMultipartFile completionPhoto = new MockMultipartFile(
                "file", "cleared-drain.jpg", "image/jpeg", "valid-jpeg-content".getBytes());

        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/maintenance/complaints/{id}/completion-image", complaintId)
                        .file(completionPhoto)
                        .header("Authorization", "Bearer " + drainageStaffToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.images[0].imageType").value("COMPLETION"))
                .andReturn();

        assertTrue(objectMapper.readTree(uploadRes.getResponse().getContentAsString())
                .get("images").get(0).get("imageUrl").asText().startsWith("/uploads/"));

        // Assigned SELLER transitions IN_PROGRESS -> RESOLVED
        StatusUpdateRequest resolveReq = StatusUpdateRequest.builder()
                .status(ComplaintStatus.RESOLVED)
                .remarks("Waterlogging cleared and drain flow restored")
                .build();

        MvcResult resolvedRes = mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaintId)
                        .header("Authorization", "Bearer " + drainageStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resolveReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt", notNullValue()))
                .andReturn();

        JsonNode resolvedJson = objectMapper.readTree(resolvedRes.getResponse().getContentAsString());
        assertEquals("RESOLVED", resolvedJson.get("status").asText());
        assertTrue(resolvedJson.get("history").size() >= 4);

        // Assigned SELLER cannot transition RESOLVED -> IN_PROGRESS (409 Conflict)
        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaintId)
                        .header("Authorization", "Bearer " + drainageStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(startWorkReq)))
                .andExpect(status().isConflict());

        // 6. Verify Admin Dashboard Analytics
        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalComplaints", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.resolvedComplaints", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totalTeams", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.complaintsByCategory.WATERLOGGING", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.complaintsByStatus.RESOLVED", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.topAffectedAreas[0].area").exists())
                .andExpect(jsonPath("$.monthlyStats[0].month").exists())
                .andExpect(jsonPath("$.teamPerformance[0].teamName").exists())
                .andExpect(jsonPath("$.averageResolutionHours").isNumber());

        // Verify drainageStaff id was present
        assertTrue(drainageStaff.getId() > 0);
    }
}
