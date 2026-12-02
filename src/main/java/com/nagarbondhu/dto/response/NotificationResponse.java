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
public class NotificationResponse {

    private Long id;
    private Long complaintId;
    private String complaintTrackingNo;
    private String message;
    private boolean read;
    private LocalDateTime createdAt;
}
