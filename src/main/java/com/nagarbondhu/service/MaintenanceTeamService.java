package com.nagarbondhu.service;

import com.nagarbondhu.dto.request.MaintenanceTeamRequest;
import com.nagarbondhu.dto.response.MaintenanceTeamResponse;
import com.nagarbondhu.dto.response.TeamMemberResponse;
import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.RoleName;
import com.nagarbondhu.exception.DuplicateResourceException;
import com.nagarbondhu.exception.InvalidOperationException;
import com.nagarbondhu.exception.ResourceNotFoundException;
import com.nagarbondhu.pattern.flyweight.CategoryMetadata;
import com.nagarbondhu.pattern.flyweight.CategoryMetadataFlyweightFactory;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.MaintenanceTeamRepository;
import com.nagarbondhu.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class MaintenanceTeamService {

    private final MaintenanceTeamRepository maintenanceTeamRepository;
    private final UserRepository userRepository;
    private final ComplaintRepository complaintRepository;

    @Transactional(readOnly = true)
    public List<MaintenanceTeamResponse> getAllTeams() {
        return maintenanceTeamRepository.findAllByOrderByIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public MaintenanceTeamResponse getTeamById(Long id) {
        MaintenanceTeam team = findTeamWithMembers(id);
        return toResponse(team);
    }

    @Transactional
    public MaintenanceTeamResponse createTeam(MaintenanceTeamRequest request) {
        String teamName = request.getTeamName().trim();
        if (maintenanceTeamRepository.existsByTeamNameIgnoreCase(teamName)) {
            throw new DuplicateResourceException("Maintenance team already exists with name: " + teamName);
        }

        Set<User> members = resolveSellerMembers(request.getMemberIds());

        MaintenanceTeam team = MaintenanceTeam.builder()
                .teamName(teamName)
                .category(request.getCategory())
                .contactPhone(trimOrNull(request.getContactPhone()))
                .zone(trimOrNull(request.getZone()))
                .active(request.getActive() == null || request.getActive())
                .members(members)
                .build();

        MaintenanceTeam saved = maintenanceTeamRepository.save(team);
        log.info("Created maintenance team '{}' (id={})", saved.getTeamName(), saved.getId());
        return toResponse(saved);
    }

    @Transactional
    public MaintenanceTeamResponse updateTeam(Long id, MaintenanceTeamRequest request) {
        MaintenanceTeam team = findTeamWithMembers(id);
        String teamName = request.getTeamName().trim();

        if (maintenanceTeamRepository.existsByTeamNameIgnoreCaseAndIdNot(teamName, id)) {
            throw new DuplicateResourceException("Maintenance team already exists with name: " + teamName);
        }

        team.setTeamName(teamName);
        team.setCategory(request.getCategory());
        team.setContactPhone(trimOrNull(request.getContactPhone()));
        team.setZone(trimOrNull(request.getZone()));
        if (request.getActive() != null) {
            team.setActive(request.getActive());
        }
        if (request.getMemberIds() != null) {
            team.setMembers(resolveSellerMembers(request.getMemberIds()));
        }

        MaintenanceTeam updated = maintenanceTeamRepository.save(team);
        log.info("Updated maintenance team '{}' (id={})", updated.getTeamName(), updated.getId());
        return toResponse(updated);
    }

    @Transactional
    public void deleteTeam(Long id) {
        MaintenanceTeam team = findTeamWithMembers(id);
        if (complaintRepository.existsByAssignedTeamId(id)) {
            throw new InvalidOperationException(
                    "Cannot delete maintenance team '" + team.getTeamName() + "' because complaints are assigned to it");
        }
        team.getMembers().clear();
        maintenanceTeamRepository.delete(team);
        log.info("Deleted maintenance team '{}' (id={})", team.getTeamName(), id);
    }

    @Transactional
    public MaintenanceTeamResponse addMember(Long teamId, Long userId) {
        MaintenanceTeam team = findTeamWithMembers(teamId);
        User user = findUserById(userId);
        validateSellerRole(user);

        boolean alreadyMember = team.getMembers().stream()
                .anyMatch(member -> member.getId().equals(userId));
        if (!alreadyMember) {
            team.getMembers().add(user);
            team = maintenanceTeamRepository.save(team);
            log.info("Added SELLER user {} (id={}) to maintenance team '{}' (id={})",
                    user.getEmail(), userId, team.getTeamName(), teamId);
        }
        return toResponse(team);
    }

    @Transactional
    public MaintenanceTeamResponse removeMember(Long teamId, Long userId) {
        MaintenanceTeam team = findTeamWithMembers(teamId);
        findUserById(userId);

        boolean removed = team.getMembers().removeIf(member -> member.getId().equals(userId));
        if (!removed) {
            throw new ResourceNotFoundException("Team member", "userId", userId);
        }

        MaintenanceTeam saved = maintenanceTeamRepository.save(team);
        log.info("Removed user id={} from maintenance team '{}' (id={})", userId, saved.getTeamName(), teamId);
        return toResponse(saved);
    }

    private MaintenanceTeam findTeamWithMembers(Long id) {
        return maintenanceTeamRepository.findWithMembersById(id)
                .orElseThrow(() -> new ResourceNotFoundException("MaintenanceTeam", "id", id));
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }

    private Set<User> resolveSellerMembers(Set<Long> memberIds) {
        if (memberIds == null || memberIds.isEmpty()) {
            return new HashSet<>();
        }
        Set<User> members = new HashSet<>();
        for (Long userId : memberIds) {
            if (userId == null) {
                continue;
            }
            User user = findUserById(userId);
            validateSellerRole(user);
            members.add(user);
        }
        return members;
    }

    private void validateSellerRole(User user) {
        boolean isSeller = user.getRoles() != null && user.getRoles().stream()
                .anyMatch(role -> role.getName() == RoleName.SELLER);
        if (!isSeller) {
            throw new InvalidOperationException(
                    "User '" + user.getEmail() + "' must have SELLER role to be assigned to a maintenance team");
        }
    }

    private String trimOrNull(String value) {
        return value != null && !value.isBlank() ? value.trim() : null;
    }

    public MaintenanceTeamResponse toResponse(MaintenanceTeam team) {
        CategoryMetadata metadata = team.getCategory() != null
                ? CategoryMetadataFlyweightFactory.getMetadata(team.getCategory())
                : null;

        List<TeamMemberResponse> memberResponses = team.getMembers() == null
                ? Collections.emptyList()
                : team.getMembers().stream()
                .sorted(Comparator.comparing(User::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(user -> TeamMemberResponse.builder()
                        .id(user.getId())
                        .name(user.getName())
                        .email(user.getEmail())
                        .phone(user.getPhone())
                        .active(user.isActive())
                        .build())
                .toList();

        return MaintenanceTeamResponse.builder()
                .id(team.getId())
                .teamName(team.getTeamName())
                .category(team.getCategory())
                .categoryDisplayName(metadata != null ? metadata.getDisplayName() : null)
                .contactPhone(team.getContactPhone())
                .zone(team.getZone())
                .active(team.isActive())
                .memberCount(memberResponses.size())
                .members(memberResponses)
                .build();
    }
}
