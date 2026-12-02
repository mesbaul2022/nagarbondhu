package com.nagarbondhu.dto.request;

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
public class AssignTeamRequest {

    @NotNull(message = "Team ID is required")
    private Long teamId;

    @Size(max = 500, message = "Remarks must not exceed 500 characters")
    private String remarks;
}
