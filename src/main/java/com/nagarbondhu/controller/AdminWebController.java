package com.nagarbondhu.controller;

import com.nagarbondhu.dto.request.AssignTeamRequest;
import com.nagarbondhu.dto.request.CreateUserRequest;
import com.nagarbondhu.dto.request.MaintenanceTeamRequest;
import com.nagarbondhu.dto.request.PriorityUpdateRequest;
import com.nagarbondhu.dto.request.UserStatusRequest;
import com.nagarbondhu.dto.response.AdminDashboardResponse;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.dto.response.MaintenanceTeamResponse;
import com.nagarbondhu.dto.response.UserResponse;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.pattern.flyweight.CategoryMetadata;
import com.nagarbondhu.pattern.flyweight.CategoryMetadataFlyweightFactory;
import com.nagarbondhu.service.AdminService;
import com.nagarbondhu.service.MaintenanceTeamService;
import com.nagarbondhu.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminWebController {

    private static final Set<String> ALLOWED_STAFF_ROLES = Set.of("SELLER", "ADMIN");

    private final AdminService adminService;
    private final MaintenanceTeamService maintenanceTeamService;
    private final UserService userService;

    @GetMapping("/dashboard")
    public String dashboard(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) ComplaintCategory category,
            @RequestParam(required = false) ComplaintPriority priority,
            @RequestParam(required = false) String wardNo,
            @RequestParam(defaultValue = "complaints") String tab,
            Model model) {

        AdminDashboardResponse dashboard = adminService.getDashboard();
        List<ComplaintResponse> complaints = adminService.getComplaints(status, category, priority, wardNo);
        List<UserResponse> users = userService.getAllUsers();
        List<MaintenanceTeamResponse> teams = maintenanceTeamService.getAllTeams();

        List<UserResponse> sellerUsers = users.stream()
                .filter(user -> user.getRoles() != null && user.getRoles().contains("SELLER"))
                .toList();

        Map<String, CategoryMetadata> categoryMetadataMap = new LinkedHashMap<>();
        for (ComplaintCategory cat : ComplaintCategory.values()) {
            categoryMetadataMap.put(cat.name(), CategoryMetadataFlyweightFactory.getMetadata(cat));
        }

        model.addAttribute("dashboard", dashboard);
        model.addAttribute("complaints", complaints);
        model.addAttribute("users", users);
        model.addAttribute("sellerUsers", sellerUsers);
        model.addAttribute("teams", teams);
        model.addAttribute("categories", ComplaintCategory.values());
        model.addAttribute("statuses", ComplaintStatus.values());
        model.addAttribute("priorities", ComplaintPriority.values());
        model.addAttribute("categoryMetadataMap", categoryMetadataMap);
        String resolvedTab = Set.of("complaints", "users", "teams").contains(tab) ? tab : "complaints";
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("selectedPriority", priority);
        model.addAttribute("selectedWardNo", wardNo);
        model.addAttribute("activeTab", resolvedTab);

        return "admin/dashboard";
    }

    @PostMapping("/complaints/{id}/assign")
    public String assignTeam(
            @PathVariable Long id,
            @RequestParam Long teamId,
            @RequestParam(required = false) String remarks,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            ComplaintResponse updated = adminService.assignTeam(
                    id,
                    AssignTeamRequest.builder()
                            .teamId(teamId)
                            .remarks(remarks)
                            .build(),
                    authentication.getName());
            redirectAttributes.addFlashAttribute(
                    "success",
                    "Complaint " + updated.getTrackingNo() + " assigned to " + updated.getAssignedTeamName() + ".");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/dashboard?tab=complaints";
    }

    @PostMapping("/complaints/{id}/priority")
    public String updatePriority(
            @PathVariable Long id,
            @RequestParam ComplaintPriority priority,
            @RequestParam(required = false) String remarks,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            ComplaintResponse updated = adminService.updatePriority(
                    id,
                    PriorityUpdateRequest.builder()
                            .priority(priority)
                            .remarks(remarks)
                            .build(),
                    authentication.getName());
            redirectAttributes.addFlashAttribute(
                    "success",
                    "Priority for " + updated.getTrackingNo() + " updated to " + updated.getPriority() + ".");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/dashboard?tab=complaints";
    }

    @PostMapping("/users")
    public String createUser(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam(required = false) String phone,
            @RequestParam(defaultValue = "SELLER") String role,
            RedirectAttributes redirectAttributes) {
        String normalizedRole = role != null ? role.trim().toUpperCase() : "";
        if (!ALLOWED_STAFF_ROLES.contains(normalizedRole)) {
            redirectAttributes.addFlashAttribute("error", "Role must be SELLER or ADMIN.");
            return "redirect:/admin/dashboard?tab=users";
        }
        if (name == null || name.isBlank() || name.trim().length() < 2) {
            redirectAttributes.addFlashAttribute("error", "Name must be at least 2 characters.");
            return "redirect:/admin/dashboard?tab=users";
        }
        if (email == null || email.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Email is required.");
            return "redirect:/admin/dashboard?tab=users";
        }
        if (password == null || password.length() < 6) {
            redirectAttributes.addFlashAttribute("error", "Password must be at least 6 characters.");
            return "redirect:/admin/dashboard?tab=users";
        }

        try {
            CreateUserRequest request = CreateUserRequest.builder()
                    .name(name.trim())
                    .email(email.trim())
                    .password(password)
                    .phone(phone)
                    .roles(Set.of(normalizedRole))
                    .build();
            UserResponse created = userService.createUserByAdmin(request);
            redirectAttributes.addFlashAttribute(
                    "success",
                    "Created " + normalizedRole + " account for " + created.getEmail() + ".");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/dashboard?tab=users";
    }

    @PostMapping("/users/{id}/status")
    public String updateUserStatus(
            @PathVariable Long id,
            @RequestParam boolean active,
            RedirectAttributes redirectAttributes) {
        try {
            UserResponse updated = userService.updateStatus(
                    id,
                    UserStatusRequest.builder().active(active).build());
            String actionLabel = updated.isActive() ? "activated" : "blocked";
            redirectAttributes.addFlashAttribute(
                    "success",
                    "User " + updated.getEmail() + " has been " + actionLabel + ".");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/dashboard?tab=users";
    }

    @PostMapping("/teams")
    public String createTeam(
            @RequestParam String teamName,
            @RequestParam ComplaintCategory category,
            @RequestParam(required = false) String contactPhone,
            @RequestParam(required = false) String zone,
            RedirectAttributes redirectAttributes) {
        if (teamName == null || teamName.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Team name is required.");
            return "redirect:/admin/dashboard?tab=teams";
        }

        try {
            MaintenanceTeamResponse created = maintenanceTeamService.createTeam(
                    MaintenanceTeamRequest.builder()
                            .teamName(teamName.trim())
                            .category(category)
                            .contactPhone(contactPhone)
                            .zone(zone)
                            .active(true)
                            .build());
            redirectAttributes.addFlashAttribute(
                    "success",
                    "Created maintenance team '" + created.getTeamName() + "'.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/dashboard?tab=teams";
    }

    @PostMapping("/teams/{teamId}/members")
    public String addTeamMember(
            @PathVariable Long teamId,
            @RequestParam Long userId,
            RedirectAttributes redirectAttributes) {
        try {
            MaintenanceTeamResponse updated = maintenanceTeamService.addMember(teamId, userId);
            redirectAttributes.addFlashAttribute(
                    "success",
                    "Member added to '" + updated.getTeamName() + "'.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/dashboard?tab=teams";
    }

    @PostMapping("/teams/{teamId}/members/{userId}/remove")
    public String removeTeamMember(
            @PathVariable Long teamId,
            @PathVariable Long userId,
            RedirectAttributes redirectAttributes) {
        try {
            MaintenanceTeamResponse updated = maintenanceTeamService.removeMember(teamId, userId);
            redirectAttributes.addFlashAttribute(
                    "success",
                    "Member removed from '" + updated.getTeamName() + "'.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/dashboard?tab=teams";
    }
}
