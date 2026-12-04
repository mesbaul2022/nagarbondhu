package com.nagarbondhu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.nagarbondhu.dto.request.CreateComplaintRequest;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.ComplaintHistory;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.pattern.factory.ComplaintFactory;
import com.nagarbondhu.repository.ComplaintHistoryRepository;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ComplaintControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Autowired
    private ComplaintFactory complaintFactory;

    @Test
    void buyerCreatesComplaint_returns201AndPersistsInitialHistory() throws Exception {
        String buyerToken = obtainJwt("resident@nagarbondhu.gov.bd", "Resident@123");

        CreateComplaintRequest request = CreateComplaintRequest.builder()
                .title("Severe Waterlogging on Mirpur Road")
                .description("Rainwater submerged main intersection after clogged culvert")
                .category(ComplaintCategory.WATERLOGGING)
                .location("Mirpur Road 10, Dhaka")
                .wardNo("Ward-10")
                .build();

        MvcResult result = mockMvc.perform(post("/api/v1/complaints")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.trackingNo", notNullValue()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].newStatus").value("PENDING"))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        Long complaintId = json.get("id").asLong();
        String trackingNo = json.get("trackingNo").asText();

        Complaint persisted = complaintRepository.findByTrackingNo(trackingNo).orElseThrow();
        assertEquals(ComplaintStatus.PENDING, persisted.getStatus());

        List<ComplaintHistory> historyList = complaintHistoryRepository.findByComplaintIdOrderByChangedAtAsc(complaintId);
        assertEquals(1, historyList.size());
        assertNull(historyList.get(0).getOldStatus());
        assertEquals(ComplaintStatus.PENDING, historyList.get(0).getNewStatus());
    }

    @Test
    void publicTrackComplaint_returns200WithoutAuthorizationHeader() throws Exception {
        User resident = userRepository.findByEmail("resident@nagarbondhu.gov.bd").orElseThrow();

        CreateComplaintRequest createReq = CreateComplaintRequest.builder()
                .title("Streetlight Outage on Main Avenue")
                .description("Three consecutive poles are dark at night")
                .category(ComplaintCategory.BROKEN_STREETLIGHT)
                .location("Banani Road 11")
                .wardNo("Ward-19")
                .priority(ComplaintPriority.MEDIUM)
                .build();

        Complaint savedComplaint = complaintRepository.save(complaintFactory.createComplaint(createReq, resident));
        complaintHistoryRepository.save(ComplaintHistory.builder()
                .complaint(savedComplaint)
                .updatedBy(resident)
                .oldStatus(null)
                .newStatus(ComplaintStatus.PENDING)
                .remarks("Complaint submitted by resident")
                .build());

        mockMvc.perform(get("/api/v1/complaints/track/{trackingNo}", savedComplaint.getTrackingNo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingNo").value(savedComplaint.getTrackingNo()))
                .andExpect(jsonPath("$.title").value("Streetlight Outage on Main Avenue"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].newStatus").value("PENDING"));

        assertTrue(savedComplaint.getTrackingNo().length() <= 20);
    }

    @Test
    void sellerAttemptingCreateComplaint_returns403Forbidden() throws Exception {
        String sellerToken = obtainJwt("drainage.staff@nagarbondhu.gov.bd", "Staff@123");

        CreateComplaintRequest request = CreateComplaintRequest.builder()
                .title("Unauthorized Seller Complaint Attempt")
                .description("Maintenance staff should not create resident tickets via BUYER endpoint")
                .category(ComplaintCategory.BLOCKED_DRAINAGE)
                .location("Dhanmondi Road 27")
                .wardNo("Ward-15")
                .build();

        mockMvc.perform(post("/api/v1/complaints")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void createComplaintWithBlankTitle_returns400WithValidationFieldErrors() throws Exception {
        String buyerToken = obtainJwt("resident@nagarbondhu.gov.bd", "Resident@123");

        CreateComplaintRequest invalidRequest = CreateComplaintRequest.builder()
                .title("   ")
                .description("Valid description for validation test")
                .category(ComplaintCategory.DAMAGED_ROAD)
                .location("Uttara Sector 7")
                .wardNo("Ward-1")
                .build();

        mockMvc.perform(post("/api/v1/complaints")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title", notNullValue()));
    }
}
