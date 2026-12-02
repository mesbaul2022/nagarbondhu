package com.nagarbondhu.dto.request;

import com.nagarbondhu.entity.enums.ComplaintPriority;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriorityUpdateRequest {

    @NotNull(message = "Priority is required")
    private ComplaintPriority priority;

    @Size(max = 500, message = "Remarks must not exceed 500 characters")
    private String remarks;
}
