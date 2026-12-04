package com.nagarbondhu.controller;

import com.nagarbondhu.dto.request.StatusUpdateRequest;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.service.MaintenanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/maintenance")
@PreAuthorize("hasRole('SELLER')")
@RequiredArgsConstructor
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    @GetMapping("/assigned")
    public ResponseEntity<List<ComplaintResponse>> getAssignedComplaints(Authentication authentication) {
        return ResponseEntity.ok(maintenanceService.getAssignedComplaints(authentication.getName()));
    }

    @PatchMapping("/complaints/{id}/status")
    public ResponseEntity<ComplaintResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(maintenanceService.updateComplaintStatus(
                id,
                request.getTargetStatus(),
                request.getRemarks(),
                authentication.getName()));
    }

    @PostMapping(value = "/complaints/{id}/completion-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<ComplaintResponse> uploadCompletionImage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        ComplaintResponse response = maintenanceService.uploadCompletionImage(id, file, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
