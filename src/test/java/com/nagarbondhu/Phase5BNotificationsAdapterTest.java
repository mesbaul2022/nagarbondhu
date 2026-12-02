package com.nagarbondhu;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nagarbondhu.dto.request.AssignTeamRequest;
import com.nagarbondhu.dto.request.CreateComplaintRequest;
import com.nagarbondhu.dto.request.LoginRequest;
import com.nagarbondhu.dto.request.StatusUpdateRequest;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase5BNotificationsAdapterTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MaintenanceTeamRepository maintenanceTeamRepository;

    private String loginAndGetToken(String email, String password) throws Exception {
        LoginRequest loginRequest = new LoginRequest(email, password);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asText();
    }

    @Test
    void notificationsAdapterFlowAndOwnershipCheck() throws Exception {
        String adminToken = loginAndGetToken("admin@nagarbondhu.gov.bd", "Admin@123");
        String residentToken = loginAndGetToken("resident@nagarbondhu.gov.bd", "Resident@123");
        String drainageStaffToken = loginAndGetToken("drainage.staff@nagarbondhu.gov.bd", "Staff@123");
        String roadStaffToken = loginAndGetToken("road.staff@nagarbondhu.gov.bd", "Staff@123");

        CreateComplaintRequest complaintReq = CreateComplaintRequest.builder()
                .title("Blocked storm drain in Dhanmondi")
                .description("Water accumulating near Road 27 junction.")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Dhanmondi Road 27")
                .wardNo("Ward-15")
                .priority(ComplaintPriority.HIGH)
                .build();

        MvcResult createdRes = mockMvc.perform(post("/api/v1/complaints")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(complaintReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationCount").value(0))
                .andReturn();

        long complaintId = objectMapper.readTree(createdRes.getResponse().getContentAsString())
                .get("id").asLong();

        long drainageTeamId = maintenanceTeamRepository.findAllByOrderByIdAsc().stream()
                .filter(t -> t.getTeamName().equals("Drainage Rapid Unit"))
                .findFirst()
                .orElseThrow()
                .getId();

        AssignTeamRequest assignReq = AssignTeamRequest.builder()
                .teamId(drainageTeamId)
                .remarks("Dispatching drainage crew")
                .build();

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/assign", complaintId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationCount", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.lastNotificationMessage", containsString("Drainage Rapid Unit")));

        StatusUpdateRequest statusReq = StatusUpdateRequest.builder()
                .status(ComplaintStatus.IN_PROGRESS)
                .remarks("Crew started clearing blockage")
                .build();

        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaintId)
                        .header("Authorization", "Bearer " + drainageStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationCount", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.lastNotificationMessage", containsString("IN_PROGRESS")));

        // Resident fetches notifications + unreadCount
        MvcResult residentNotificationsRes = mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.notifications[0].id", notNullValue()))
                .andReturn();

        JsonNode residentNotifsJson = objectMapper.readTree(residentNotificationsRes.getResponse().getContentAsString());
        long initialUnread = residentNotifsJson.get("unreadCount").asLong();
        long firstNotificationId = residentNotifsJson.get("notifications").get(0).get("id").asLong();

        // Another user cannot mark resident's notification as read -> 403 Forbidden
        mockMvc.perform(patch("/api/v1/notifications/{id}/read", firstNotificationId)
                        .header("Authorization", "Bearer " + roadStaffToken))
                .andExpect(status().isForbidden());

        // Resident marks own notification as read -> 200 OK & unreadCount decrements
        mockMvc.perform(patch("/api/v1/notifications/{id}/read", firstNotificationId)
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        MvcResult afterReadRes = mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andReturn();

        long afterUnread = objectMapper.readTree(afterReadRes.getResponse().getContentAsString())
                .get("unreadCount").asLong();
        assertEquals(initialUnread - 1, afterUnread);

        // Drainage staff also received team assignment notification
        MvcResult staffNotifsRes = mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + drainageStaffToken))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(objectMapper.readTree(staffNotifsRes.getResponse().getContentAsString())
                .get("unreadCount").asLong() >= 1);
    }
}
