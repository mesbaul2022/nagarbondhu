package com.nagarbondhu.service;

import com.nagarbondhu.dto.request.AssignTeamRequest;
import com.nagarbondhu.dto.request.PriorityUpdateRequest;
import com.nagarbondhu.dto.response.AdminDashboardResponse;
import com.nagarbondhu.dto.response.AdminDashboardResponse.AreaStat;
import com.nagarbondhu.dto.response.AdminDashboardResponse.MonthlyStat;
import com.nagarbondhu.dto.response.AdminDashboardResponse.TeamPerformanceStat;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.ComplaintHistory;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.exception.InvalidOperationException;
import com.nagarbondhu.exception.ResourceNotFoundException;
import com.nagarbondhu.pattern.adapter.NotificationDispatcher;
import com.nagarbondhu.repository.ComplaintHistoryRepository;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import com.nagarbondhu.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminService {

    private static final int TOP_AFFECTED_AREAS_LIMIT = 5;

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository complaintHistoryRepository;
    private final MaintenanceTeamRepository maintenanceTeamRepository;
    private final UserRepository userRepository;
    private final ComplaintServiceImpl complaintService;
    private final NotificationDispatcher notificationDispatcher;

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getComplaints(
            ComplaintStatus status,
            ComplaintCategory category,
            ComplaintPriority priority,
            String wardNo) {
        Specification<Complaint> spec = buildFilterSpecification(status, category, priority, wardNo);
        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt");
        return complaintRepository.findAll(spec, sort).stream()
                .map(complaintService::toResponse)
                .toList();
    }

    @Transactional
    public ComplaintResponse assignTeam(Long complaintId, AssignTeamRequest request, String adminEmail) {
        Complaint complaint = findComplaintById(complaintId);
        MaintenanceTeam team = maintenanceTeamRepository.findWithMembersById(request.getTeamId())
                .orElseThrow(() -> new ResourceNotFoundException("MaintenanceTeam", "id", request.getTeamId()));

        if (!team.isActive()) {
            throw new InvalidOperationException(
                    "Cannot assign complaint to inactive maintenance team '" + team.getTeamName() + "'");
        }

        User admin = findUserByEmail(adminEmail);
        complaint.setAssignedTeam(team);
        Complaint savedComplaint = complaintRepository.save(complaint);

        String remarks = hasText(request.getRemarks())
                ? request.getRemarks().trim()
                : "Assigned to maintenance team: " + team.getTeamName();

        recordHistory(savedComplaint, admin, savedComplaint.getStatus(), savedComplaint.getStatus(), remarks);

        if (team.getMembers() != null) {
            String staffMessage = "Complaint " + savedComplaint.getTrackingNo()
                    + " (" + savedComplaint.getTitle() + ") has been assigned to your team '"
                    + team.getTeamName() + "'.";
            for (User member : team.getMembers()) {
                notificationDispatcher.dispatch(member, savedComplaint, staffMessage);
            }
        }
        notificationDispatcher.dispatch(
                savedComplaint.getReporter(),
                savedComplaint,
                "Your complaint " + savedComplaint.getTrackingNo()
                        + " has been assigned to maintenance team '" + team.getTeamName() + "'."
        );

        log.info("Admin {} assigned complaint {} to team '{}'",
                admin.getEmail(), savedComplaint.getTrackingNo(), team.getTeamName());
        return complaintService.toResponse(savedComplaint);
    }

    @Transactional
    public ComplaintResponse updatePriority(Long complaintId, PriorityUpdateRequest request, String adminEmail) {
        Complaint complaint = findComplaintById(complaintId);
        User admin = findUserByEmail(adminEmail);

        ComplaintPriority oldPriority = complaint.getPriority();
        complaint.setPriority(request.getPriority());
        Complaint savedComplaint = complaintRepository.save(complaint);

        String remarks = hasText(request.getRemarks())
                ? request.getRemarks().trim()
                : "Priority updated from " + oldPriority + " to " + request.getPriority();

        recordHistory(savedComplaint, admin, savedComplaint.getStatus(), savedComplaint.getStatus(), remarks);

        log.info("Admin {} updated priority of complaint {} from {} to {}",
                admin.getEmail(), savedComplaint.getTrackingNo(), oldPriority, request.getPriority());
        return complaintService.toResponse(savedComplaint);
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {
        List<Complaint> complaints = complaintRepository.findAllByOrderByCreatedAtDesc();
        List<MaintenanceTeam> teams = maintenanceTeamRepository.findAllByOrderByIdAsc();

        Map<String, Long> complaintsByCategory = new LinkedHashMap<>();
        for (ComplaintCategory cat : ComplaintCategory.values()) {
            complaintsByCategory.put(cat.name(), 0L);
        }

        Map<String, Long> complaintsByStatus = new LinkedHashMap<>();
        for (ComplaintStatus st : ComplaintStatus.values()) {
            complaintsByStatus.put(st.name(), 0L);
        }

        Map<String, Long> areaCounts = new HashMap<>();
        Map<YearMonth, long[]> monthlyCounters = new TreeMap<>();
        Map<Long, List<Complaint>> complaintsByTeamId = new HashMap<>();

        long pendingCount = 0;
        long inProgressCount = 0;
        long resolvedCount = 0;
        long reopenedCount = 0;
        double totalResolutionHoursSum = 0.0;
        long resolvedWithTimestampCount = 0;

        for (Complaint complaint : complaints) {
            if (complaint.getCategory() != null) {
                complaintsByCategory.merge(complaint.getCategory().name(), 1L, Long::sum);
            }
            ComplaintStatus status = complaint.getStatus();
            if (status != null) {
                complaintsByStatus.merge(status.name(), 1L, Long::sum);
                switch (status) {
                    case PENDING -> pendingCount++;
                    case IN_PROGRESS -> inProgressCount++;
                    case RESOLVED -> resolvedCount++;
                    case REOPENED -> reopenedCount++;
                }
            }

            String area = resolveAreaLabel(complaint);
            areaCounts.merge(area, 1L, Long::sum);

            if (complaint.getCreatedAt() != null) {
                YearMonth ym = YearMonth.from(complaint.getCreatedAt());
                long[] counts = monthlyCounters.computeIfAbsent(ym, k -> new long[2]);
                counts[0]++;
                if (status == ComplaintStatus.RESOLVED) {
                    counts[1]++;
                }
            }

            if (complaint.getAssignedTeam() != null && complaint.getAssignedTeam().getId() != null) {
                complaintsByTeamId
                        .computeIfAbsent(complaint.getAssignedTeam().getId(), k -> new ArrayList<>())
                        .add(complaint);
            }

            if (complaint.getCreatedAt() != null && complaint.getResolvedAt() != null) {
                totalResolutionHoursSum += computeResolutionHours(complaint);
                resolvedWithTimestampCount++;
            }
        }

        List<AreaStat> topAffectedAreas = areaCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(TOP_AFFECTED_AREAS_LIMIT)
                .map(entry -> AreaStat.builder()
                        .area(entry.getKey())
                        .complaintCount(entry.getValue())
                        .build())
                .toList();

        List<MonthlyStat> monthlyStats = monthlyCounters.entrySet().stream()
                .map(entry -> MonthlyStat.builder()
                        .month(entry.getKey().toString())
                        .totalCount(entry.getValue()[0])
                        .resolvedCount(entry.getValue()[1])
                        .build())
                .toList();

        List<TeamPerformanceStat> teamPerformance = teams.stream()
                .map(team -> buildTeamPerformanceStat(team, complaintsByTeamId.getOrDefault(team.getId(), List.of())))
                .toList();

        double averageResolutionHours = resolvedWithTimestampCount > 0
                ? roundTwoDecimals(totalResolutionHoursSum / resolvedWithTimestampCount)
                : 0.0;

        return AdminDashboardResponse.builder()
                .totalComplaints(complaints.size())
                .pendingComplaints(pendingCount)
                .inProgressComplaints(inProgressCount)
                .resolvedComplaints(resolvedCount)
                .reopenedComplaints(reopenedCount)
                .totalTeams(teams.size())
                .complaintsByCategory(complaintsByCategory)
                .complaintsByStatus(complaintsByStatus)
                .topAffectedAreas(topAffectedAreas)
                .monthlyStats(monthlyStats)
                .teamPerformance(teamPerformance)
                .averageResolutionHours(averageResolutionHours)
                .build();
    }

    private TeamPerformanceStat buildTeamPerformanceStat(MaintenanceTeam team, List<Complaint> teamComplaints) {
        long assignedCount = teamComplaints.size();
        long resolvedCount = 0;
        double resolutionHoursSum = 0.0;
        long resolvedWithTimestampCount = 0;

        for (Complaint complaint : teamComplaints) {
            if (complaint.getStatus() == ComplaintStatus.RESOLVED) {
                resolvedCount++;
            }
            if (complaint.getCreatedAt() != null && complaint.getResolvedAt() != null) {
                resolutionHoursSum += computeResolutionHours(complaint);
                resolvedWithTimestampCount++;
            }
        }

        double avgHours = resolvedWithTimestampCount > 0
                ? roundTwoDecimals(resolutionHoursSum / resolvedWithTimestampCount)
                : 0.0;

        return TeamPerformanceStat.builder()
                .teamId(team.getId())
                .teamName(team.getTeamName())
                .category(team.getCategory() != null ? team.getCategory().name() : null)
                .assignedCount(assignedCount)
                .resolvedCount(resolvedCount)
                .averageResolutionHours(avgHours)
                .build();
    }

    private Specification<Complaint> buildFilterSpecification(
            ComplaintStatus status,
            ComplaintCategory category,
            ComplaintPriority priority,
            String wardNo) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (hasText(wardNo)) {
                predicates.add(cb.equal(
                        cb.lower(root.get("wardNo")),
                        wardNo.trim().toLowerCase(Locale.ROOT)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private void recordHistory(
            Complaint complaint,
            User updatedBy,
            ComplaintStatus oldStatus,
            ComplaintStatus newStatus,
            String remarks) {
        ComplaintHistory history = ComplaintHistory.builder()
                .complaint(complaint)
                .updatedBy(updatedBy)
                .oldStatus(oldStatus)
                .newStatus(newStatus)
                .remarks(remarks)
                .build();
        ComplaintHistory savedHistory = complaintHistoryRepository.save(history);
        ComplaintHistory effectiveHistory = savedHistory != null ? savedHistory : history;
        if (complaint.getHistory() != null) {
            complaint.getHistory().add(effectiveHistory);
        }
    }

    private String resolveAreaLabel(Complaint complaint) {
        if (hasText(complaint.getWardNo())) {
            return complaint.getWardNo().trim();
        }
        if (hasText(complaint.getLocation())) {
            return complaint.getLocation().trim();
        }
        return "Unspecified";
    }

    private double computeResolutionHours(Complaint complaint) {
        long millis = Duration.between(complaint.getCreatedAt(), complaint.getResolvedAt()).toMillis();
        return Math.max(0.0, millis / 3_600_000.0);
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private Complaint findComplaintById(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint", "id", id));
    }

    private User findUserByEmail(String email) {
        if (!hasText(email)) {
            throw new IllegalArgumentException("Authenticated user email is required");
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalized));
    }
}
