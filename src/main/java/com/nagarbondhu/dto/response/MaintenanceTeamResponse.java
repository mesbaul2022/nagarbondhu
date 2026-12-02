package com.nagarbondhu.dto.response;

import com.nagarbondhu.entity.enums.ComplaintCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceTeamResponse {

    private Long id;
    private String teamName;
    private ComplaintCategory category;
    private String categoryDisplayName;
    private String contactPhone;
    private String zone;
    private boolean active;
    private int memberCount;
    private List<TeamMemberResponse> members;
}
