package com.nagarbondhu.controller;

import com.nagarbondhu.dto.request.StatusUpdateRequest;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.dto.response.NotificationListResponse;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.service.MaintenanceService;
import com.nagarbondhu.service.NotificationService;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/maintenance")
@PreAuthorize("hasRole('SELLER')")
@RequiredArgsConstructor
@Slf4j
public class MaintenanceWebController {

    private final MaintenanceService maintenanceService;
    private final NotificationService notificationService;

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        String sellerEmail = authentication.getName();
        List<ComplaintResponse> assignedComplaints = maintenanceService.getAssignedComplaints(sellerEmail);
        NotificationListResponse notificationsResponse = notificationService.getUserNotifications(sellerEmail);

        long actionablePendingCount = assignedComplaints.stream()
                .filter(c -> c.getStatus() == ComplaintStatus.PENDING || c.getStatus() == ComplaintStatus.REOPENED)
                .count();
        long inProgressCount = assignedComplaints.stream()
                .filter(c -> c.getStatus() == ComplaintStatus.IN_PROGRESS)
                .count();
        long resolvedCount = assignedComplaints.stream()
                .filter(c -> c.getStatus() == ComplaintStatus.RESOLVED)
                .count();

        model.addAttribute("assignedComplaints", assignedComplaints);
        model.addAttribute("totalAssigned", assignedComplaints.size());
        model.addAttribute("actionablePendingCount", actionablePendingCount);
        model.addAttribute("inProgressCount", inProgressCount);
        model.addAttribute("resolvedCount", resolvedCount);
        model.addAttribute("notifications", notificationsResponse.getNotifications());
        model.addAttribute("unreadCount", notificationsResponse.getUnreadCount());

        return "maintenance/dashboard";
    }

    @PostMapping("/complaints/{id}/status")
    public String updateStatus(
            @PathVariable Long id,
            @RequestParam ComplaintStatus status,
            @RequestParam(required = false) String remarks,
            @RequestParam(value = "completionImage", required = false) MultipartFile completionImage,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        String sellerEmail = authentication.getName();
        try {
            ComplaintResponse updated = maintenanceService.updateComplaintStatus(
                    id,
                    StatusUpdateRequest.builder()
                            .status(status)
                            .remarks(remarks)
                            .build(),
                    sellerEmail);

            if (completionImage != null && !completionImage.isEmpty()) {
                try {
                    maintenanceService.uploadCompletionImage(id, completionImage, sellerEmail);
                    redirectAttributes.addFlashAttribute(
                            "success",
                            "Complaint " + updated.getTrackingNo() + " updated to " + updated.getStatus()
                                    + " with completion photo.");
                } catch (Exception imgEx) {
                    log.warn("Status updated for {} but completion image failed: {}",
                            updated.getTrackingNo(), imgEx.getMessage());
                    redirectAttributes.addFlashAttribute(
                            "success",
                            "Complaint " + updated.getTrackingNo() + " updated to " + updated.getStatus() + ".");
                    redirectAttributes.addFlashAttribute(
                            "error",
                            "Completion photo upload failed: " + imgEx.getMessage());
                }
            } else {
                redirectAttributes.addFlashAttribute(
                        "success",
                        "Complaint " + updated.getTrackingNo() + " updated to " + updated.getStatus() + ".");
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/maintenance/dashboard";
    }

    @PostMapping("/notifications/{id}/read")
    public String markNotificationRead(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            notificationService.markAsRead(id, authentication.getName());
            redirectAttributes.addFlashAttribute("success", "Notification marked as read.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/maintenance/dashboard";
    }
}
