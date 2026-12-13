package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.auth.DependentProfileDto;
import com.team9.appointment.dto.auth.SaveDependentRequest;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.DependentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dependents")
@PreAuthorize("hasRole('CUSTOMER')")
public class DependentController {

    private final DependentService dependentService;

    public DependentController(DependentService dependentService) {
        this.dependentService = dependentService;
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<DependentProfileDto>>> getMyDependents(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Family & dependent profiles fetched",
                dependentService.getMyDependents(currentUser.getId())
        ));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DependentProfileDto>> createDependent(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody SaveDependentRequest request
    ) {
        DependentProfileDto created = dependentService.createDependent(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Dependent profile added", created));
    }

    @PutMapping("/{dependentId}")
    public ResponseEntity<ApiResponse<DependentProfileDto>> updateDependent(
            @PathVariable Long dependentId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody SaveDependentRequest request
    ) {
        DependentProfileDto updated = dependentService.updateDependent(currentUser.getId(), dependentId, request);
        return ResponseEntity.ok(ApiResponse.ok("Dependent profile updated", updated));
    }

    @DeleteMapping("/{dependentId}")
    public ResponseEntity<ApiResponse<Void>> deleteDependent(
            @PathVariable Long dependentId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        dependentService.deleteDependent(currentUser.getId(), dependentId);
        return ResponseEntity.ok(ApiResponse.ok("Dependent profile removed", null));
    }
}
