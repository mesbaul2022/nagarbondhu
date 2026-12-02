package com.nagarbondhu.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedbackResponse {

    private Long id;
    private Long complaintId;
    private String trackingNo;
    private Long userId;
    private String userName;
    private Integer rating;
    private String comment;
    private boolean issueResolvedConfirmed;
    private LocalDateTime createdAt;
}
