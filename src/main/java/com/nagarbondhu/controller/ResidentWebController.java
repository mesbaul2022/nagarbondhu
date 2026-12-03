package com.nagarbondhu.controller;

import com.nagarbondhu.dto.request.CreateComplaintRequest;
import com.nagarbondhu.dto.request.FeedbackRequest;
import com.nagarbondhu.dto.request.ReopenRequest;
import com.nagarbondhu.dto.request.UpdateComplaintRequest;
import com.nagarbondhu.dto.response.ComplaintHistoryResponse;
import com.nagarbondhu.dto.response.ComplaintImageResponse;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.dto.response.NotificationListResponse;
import com.nagarbondhu.dto.response.TrackingResponse;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.entity.enums.ImageType;
import com.nagarbondhu.exception.ResourceNotFoundException;
import com.nagarbondhu.pattern.flyweight.CategoryMetadata;
import com.nagarbondhu.pattern.flyweight.CategoryMetadataFlyweightFactory;
import com.nagarbondhu.pattern.proxy.ComplaintAccessProxy;
import com.nagarbondhu.service.FeedbackService;
import com.nagarbondhu.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
@Slf4j
public class ResidentWebController {

    private final ComplaintAccessProxy complaintAccessProxy;
    private final FeedbackService feedbackService;
    private final NotificationService notificationService;

    @GetMapping("/track")
    public String trackByQuery(
            @RequestParam(required = false) String trackingNo,
            Model model) {
        if (trackingNo != null && !trackingNo.isBlank()) {
            loadTrackingDetails(trackingNo.trim(), model);
        }
        return "track";
    }

    @GetMapping("/track/{trackingNo}")
    public String trackByPath(
            @PathVariable String trackingNo,
            Model model) {
        loadTrackingDetails(trackingNo != null ? trackingNo.trim() : "", model);
        return "track";
    }

    @GetMapping("/resident/dashboard")
    @PreAuthorize("hasRole('BUYER')")
    public String residentDashboard(Authentication authentication, Model model) {
        populateDashboardModel(authentication.getName(), model);
        if (!model.containsAttribute("createComplaintRequest")) {
            model.addAttribute("createComplaintRequest", new CreateComplaintRequest());
        }
        return "resident/dashboard";
    }

    @PostMapping("/resident/complaints")
    @PreAuthorize("hasRole('BUYER')")
    public String submitComplaint(
            @Valid @ModelAttribute("createComplaintRequest") CreateComplaintRequest request,
            BindingResult bindingResult,
            @RequestParam(value = "image", required = false) MultipartFile image,
            Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            populateDashboardModel(authentication.getName(), model);
            return "resident/dashboard";
        }

        try {
            ComplaintResponse created = complaintAccessProxy.createComplaint(request, authentication.getName());
            if (image != null && !image.isEmpty()) {
                try {
                    complaintAccessProxy.uploadEvidenceImage(created.getId(), image, authentication.getName());
                    redirectAttributes.addFlashAttribute(
                            "success",
                            "Complaint submitted with evidence photo! Tracking No: " + created.getTrackingNo());
                } catch (Exception imgEx) {
                    log.warn("Complaint {} created but optional photo upload failed: {}",
                            created.getTrackingNo(), imgEx.getMessage());
                    redirectAttributes.addFlashAttribute(
                            "success",
                            "Complaint submitted! Tracking No: " + created.getTrackingNo());
                    redirectAttributes.addFlashAttribute(
                            "error",
                            "Photo upload could not be saved: " + imgEx.getMessage());
                }
            } else {
                redirectAttributes.addFlashAttribute(
                        "success",
                        "Complaint submitted successfully! Tracking No: " + created.getTrackingNo());
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/resident/dashboard";
    }

    @PostMapping("/resident/complaints/{id}/edit")
    @PreAuthorize("hasRole('BUYER')")
    public String editComplaint(
            @PathVariable Long id,
            @Valid @ModelAttribute UpdateComplaintRequest request,
            BindingResult bindingResult,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            String firstError = bindingResult.getFieldErrors().stream()
                    .findFirst()
                    .map(err -> err.getDefaultMessage() != null ? err.getDefaultMessage() : "Invalid complaint data")
                    .orElse("Invalid complaint data");
            redirectAttributes.addFlashAttribute("error", firstError);
            return "redirect:/resident/dashboard";
        }

        try {
            complaintAccessProxy.updateComplaint(id, request, authentication.getName());
            redirectAttributes.addFlashAttribute("success", "Complaint updated successfully.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/resident/dashboard";
    }

    @PostMapping("/resident/complaints/{id}/delete")
    @PreAuthorize("hasRole('BUYER')")
    public String deleteComplaint(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            complaintAccessProxy.deleteComplaint(id, authentication.getName());
            redirectAttributes.addFlashAttribute("success", "Complaint cancelled and removed.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/resident/dashboard";
    }

    @PostMapping("/resident/complaints/{id}/reopen")
    @PreAuthorize("hasRole('BUYER')")
    public String reopenComplaint(
            @PathVariable Long id,
            @Valid @ModelAttribute ReopenRequest request,
            BindingResult bindingResult,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", "Please provide a reason to reopen this complaint.");
            return "redirect:/resident/dashboard";
        }

        try {
            ComplaintResponse updated = complaintAccessProxy.reopenComplaint(id, request, authentication.getName());
            redirectAttributes.addFlashAttribute(
                    "success",
                    "Complaint " + updated.getTrackingNo() + " has been reopened for follow-up.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/resident/dashboard";
    }

    @PostMapping("/resident/complaints/{id}/feedback")
    @PreAuthorize("hasRole('BUYER')")
    public String submitFeedback(
            @PathVariable Long id,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) String comment,
            @RequestParam(defaultValue = "false") boolean issueResolvedConfirmed,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        if (rating == null || rating < 1 || rating > 5) {
            redirectAttributes.addFlashAttribute("error", "Please select a rating between 1 and 5 stars.");
            return "redirect:/resident/dashboard";
        }

        try {
            FeedbackRequest feedbackRequest = FeedbackRequest.builder()
                    .complaintId(id)
                    .rating(rating)
                    .comment(comment)
                    .issueResolvedConfirmed(issueResolvedConfirmed)
                    .build();
            feedbackService.submitFeedback(feedbackRequest, authentication.getName());
            redirectAttributes.addFlashAttribute(
                    "success",
                    "Thank you for submitting your " + rating + "-star feedback!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/resident/dashboard";
    }

    @PostMapping("/resident/notifications/{id}/read")
    @PreAuthorize("hasRole('BUYER')")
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
        return "redirect:/resident/dashboard";
    }

    private void loadTrackingDetails(String trackingNo, Model model) {
        model.addAttribute("searchedTrackingNo", trackingNo);
        if (trackingNo.isBlank()) {
            model.addAttribute("trackingError", "Please enter a tracking number (e.g., NB-2026-00001).");
            return;
        }

        try {
            TrackingResponse tracking = complaintAccessProxy.trackByTrackingNo(trackingNo);
            List<ComplaintImageResponse> allImages = tracking.getImages() != null
                    ? tracking.getImages()
                    : Collections.emptyList();
            List<ComplaintImageResponse> evidenceImages = allImages.stream()
                    .filter(img -> img.getImageType() == ImageType.EVIDENCE)
                    .toList();
            List<ComplaintImageResponse> completionImages = allImages.stream()
                    .filter(img -> img.getImageType() == ImageType.COMPLETION)
                    .toList();

            List<ComplaintHistoryResponse> history = tracking.getHistory() != null
                    ? tracking.getHistory()
                    : Collections.emptyList();

            ComplaintStatus currentStatus = tracking.getStatus();
            boolean wasInProgress = currentStatus == ComplaintStatus.IN_PROGRESS
                    || currentStatus == ComplaintStatus.RESOLVED
                    || currentStatus == ComplaintStatus.REOPENED
                    || history.stream().anyMatch(h -> h.getNewStatus() == ComplaintStatus.IN_PROGRESS);
            boolean wasResolved = currentStatus == ComplaintStatus.RESOLVED
                    || history.stream().anyMatch(h -> h.getNewStatus() == ComplaintStatus.RESOLVED);
            boolean isReopened = currentStatus == ComplaintStatus.REOPENED;

            model.addAttribute("tracking", tracking);
            model.addAttribute("evidenceImages", evidenceImages);
            model.addAttribute("completionImages", completionImages);
            model.addAttribute("wasInProgress", wasInProgress);
            model.addAttribute("wasResolved", wasResolved);
            model.addAttribute("isReopened", isReopened);
        } catch (ResourceNotFoundException | IllegalArgumentException ex) {
            model.addAttribute(
                    "trackingError",
                    "No complaint found for tracking number \"" + trackingNo + "\". Please verify the ID and try again.");
        }
    }

    private void populateDashboardModel(String userEmail, Model model) {
        List<ComplaintResponse> complaints = complaintAccessProxy.getMyComplaints(userEmail);
        if (complaints == null) {
            complaints = Collections.emptyList();
        }
        NotificationListResponse notificationsResponse = notificationService.getUserNotifications(userEmail);
        List<com.nagarbondhu.dto.response.NotificationResponse> notifications =
                notificationsResponse != null && notificationsResponse.getNotifications() != null
                        ? notificationsResponse.getNotifications()
                        : Collections.emptyList();
        long unreadCount = notificationsResponse != null ? notificationsResponse.getUnreadCount() : 0L;

        long pendingCount = complaints.stream().filter(c -> c.getStatus() == ComplaintStatus.PENDING).count();
        long inProgressCount = complaints.stream().filter(c -> c.getStatus() == ComplaintStatus.IN_PROGRESS).count();
        long resolvedCount = complaints.stream().filter(c -> c.getStatus() == ComplaintStatus.RESOLVED).count();
        long reopenedCount = complaints.stream().filter(c -> c.getStatus() == ComplaintStatus.REOPENED).count();

        Map<String, CategoryMetadata> categoryMetadataMap = new LinkedHashMap<>();
        for (ComplaintCategory category : ComplaintCategory.values()) {
            categoryMetadataMap.put(category.name(), CategoryMetadataFlyweightFactory.getMetadata(category));
        }

        model.addAttribute("complaints", complaints);
        model.addAttribute("notifications", notifications);
        model.addAttribute("unreadCount", unreadCount);
        model.addAttribute("categories", ComplaintCategory.values());
        model.addAttribute("priorities", ComplaintPriority.values());
        model.addAttribute("categoryMetadataMap", categoryMetadataMap);
        model.addAttribute("totalComplaints", complaints.size());
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("inProgressCount", inProgressCount);
        model.addAttribute("resolvedCount", resolvedCount);
        model.addAttribute("reopenedCount", reopenedCount);
    }
}
