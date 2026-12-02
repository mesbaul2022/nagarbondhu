package com.nagarbondhu.controller;

import com.nagarbondhu.dto.request.AssignTeamRequest;
import com.nagarbondhu.dto.request.PriorityUpdateRequest;
import com.nagarbondhu.dto.response.AdminDashboardResponse;
import com.nagarbondhu.dto.response.ComplaintResponse;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/complaints")
    public ResponseEntity<List<ComplaintResponse>> getComplaints(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) ComplaintCategory category,
            @RequestParam(required = false) ComplaintPriority priority,
            @RequestParam(required = false) String wardNo) {
        return ResponseEntity.ok(adminService.getComplaints(status, category, priority, wardNo));
    }

    @PostMapping("/complaints/{id}/assign")
    public ResponseEntity<ComplaintResponse> assignTeam(
            @PathVariable Long id,
            @Valid @RequestBody AssignTeamRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(adminService.assignTeam(id, request, authentication.getName()));
    }

    @PatchMapping("/complaints/{id}/priority")
    public ResponseEntity<ComplaintResponse> updatePriority(
            @PathVariable Long id,
            @Valid @RequestBody PriorityUpdateRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(adminService.updatePriority(id, request, authentication.getName()));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardResponse> getDashboard() {
        return ResponseEntity.ok(adminService.getDashboard());
    }
}
