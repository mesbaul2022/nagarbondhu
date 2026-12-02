package com.nagarbondhu.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminDashboardResponse {

    private long totalComplaints;
    private long pendingComplaints;
    private long inProgressComplaints;
    private long resolvedComplaints;
    private long reopenedComplaints;
    private long totalTeams;
    private Map<String, Long> complaintsByCategory;
    private Map<String, Long> complaintsByStatus;
    private List<AreaStat> topAffectedAreas;
    private List<MonthlyStat> monthlyStats;
    private List<TeamPerformanceStat> teamPerformance;
    private double averageResolutionHours;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AreaStat {
        private String area;
        private long complaintCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyStat {
        private String month;
        private long totalCount;
        private long resolvedCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeamPerformanceStat {
        private Long teamId;
        private String teamName;
        private String category;
        private long assignedCount;
        private long resolvedCount;
        private double averageResolutionHours;
    }
}
