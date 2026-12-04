package com.nagarbondhu.controller;

import com.nagarbondhu.dto.request.MaintenanceTeamRequest;
import com.nagarbondhu.dto.response.MaintenanceTeamResponse;
import com.nagarbondhu.service.MaintenanceTeamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/teams")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class MaintenanceTeamController {

    private final MaintenanceTeamService maintenanceTeamService;

    @GetMapping
    public ResponseEntity<List<MaintenanceTeamResponse>> getAllTeams() {
        return ResponseEntity.ok(maintenanceTeamService.getAllTeams());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<MaintenanceTeamResponse> createTeam(@Valid @RequestBody MaintenanceTeamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(maintenanceTeamService.createTeam(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MaintenanceTeamResponse> getTeamById(@PathVariable Long id) {
        return ResponseEntity.ok(maintenanceTeamService.getTeamById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MaintenanceTeamResponse> updateTeam(
            @PathVariable Long id,
            @Valid @RequestBody MaintenanceTeamRequest request) {
        return ResponseEntity.ok(maintenanceTeamService.updateTeam(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> deleteTeam(@PathVariable Long id) {
        maintenanceTeamService.deleteTeam(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/members/{userId}")
    public ResponseEntity<MaintenanceTeamResponse> addMember(
            @PathVariable Long id,
            @PathVariable Long userId) {
        return ResponseEntity.ok(maintenanceTeamService.addMember(id, userId));
    }

    @DeleteMapping("/{id}/members/{userId}")
    public ResponseEntity<MaintenanceTeamResponse> removeMember(
            @PathVariable Long id,
            @PathVariable Long userId) {
        return ResponseEntity.ok(maintenanceTeamService.removeMember(id, userId));
    }
}
