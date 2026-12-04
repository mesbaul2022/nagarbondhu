package com.nagarbondhu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.nagarbondhu.dto.request.AssignTeamRequest;
import com.nagarbondhu.dto.request.CreateComplaintRequest;
import com.nagarbondhu.dto.request.FeedbackRequest;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FeedbackControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MaintenanceTeamRepository maintenanceTeamRepository;

    @Test
    void fullEndToEndComplaintToFeedbackLifecycle_returns200WithRating5() throws Exception {
        String buyerToken = obtainJwt("resident@nagarbondhu.gov.bd", "Resident@123");
        String adminToken = obtainJwt("admin@nagarbondhu.gov.bd", "Admin@123");
        String drainageStaffToken = obtainJwt("drainage.staff@nagarbondhu.gov.bd", "Staff@123");

        // 1. BUYER creates complaint
        CreateComplaintRequest createReq = CreateComplaintRequest.builder()
                .title("E2E Waterlogging at Karwan Bazar")
                .description("Heavy water accumulation blocking traffic lane.")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Karwan Bazar Circle")
                .wardNo("Ward-16")
                .priority(ComplaintPriority.HIGH)
                .build();

        MvcResult createResult = mockMvc.perform(post("/api/v1/complaints")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long complaintId = createdJson.get("id").asLong();

        // 2. ADMIN assigns Drainage Rapid Unit
        MaintenanceTeam drainageTeam = maintenanceTeamRepository.findAllByOrderByIdAsc().stream()
                .filter(team -> "Drainage Rapid Unit".equals(team.getTeamName()))
                .findFirst()
                .orElseThrow();

        AssignTeamRequest assignReq = AssignTeamRequest.builder()
                .teamId(drainageTeam.getId())
                .remarks("Assigned to Drainage Rapid Unit for E2E verification")
                .build();

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/assign", complaintId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedTeamId").value(drainageTeam.getId()));

        // 3. SELLER updates status to IN_PROGRESS
        String inProgressPayload = """
                {"status":"IN_PROGRESS","remarks":"Team on site clearing drains"}
                """;
        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaintId)
                        .header("Authorization", "Bearer " + drainageStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inProgressPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // 4. SELLER updates status to RESOLVED
        String resolvedPayload = """
                {"status":"RESOLVED","remarks":"Drain cleared and road dry"}
                """;
        mockMvc.perform(patch("/api/v1/maintenance/complaints/{id}/status", complaintId)
                        .header("Authorization", "Bearer " + drainageStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resolvedPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt", notNullValue()));

        // 5. BUYER submits 5-star rating
        FeedbackRequest feedbackReq = FeedbackRequest.builder()
                .complaintId(complaintId)
                .rating(5)
                .comment("Prompt municipal response and clean resolution")
                .issueResolvedConfirmed(true)
                .build();

        mockMvc.perform(post("/api/v1/feedback")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(feedbackReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5));

        // 6. GET feedback by complaint ID -> 200 OK with rating 5
        mockMvc.perform(get("/api/v1/feedback/complaint/{complaintId}", complaintId)
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complaintId").value(complaintId))
                .andExpect(jsonPath("$.rating").value(5));
    }
}
