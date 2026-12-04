package com.nagarbondhu.dto.request;

import com.nagarbondhu.entity.enums.ComplaintCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceTeamRequest {

    @NotBlank(message = "Team name is required")
    @Size(max = 120, message = "Team name must not exceed 120 characters")
    private String teamName;

    @NotNull(message = "Category is required")
    private ComplaintCategory category;

    @Size(max = 30, message = "Contact phone must not exceed 30 characters")
    private String contactPhone;

    @Size(max = 120, message = "Zone must not exceed 120 characters")
    private String zone;

    private Boolean active;

    private Set<Long> memberIds;
}
