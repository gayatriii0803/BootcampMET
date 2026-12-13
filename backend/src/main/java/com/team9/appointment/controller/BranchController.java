package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.branch.BranchResponseDto;
import com.team9.appointment.dto.branch.CreateBranchRequest;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.BranchService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/branches")
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<BranchResponseDto>>> listBranches(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "true") boolean activeOnly
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Branches fetched", branchService.listBranches(q, activeOnly)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BranchResponseDto>> getBranch(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Branch fetched", branchService.getBranch(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<BranchResponseDto>> createBranch(
            @Valid @RequestBody CreateBranchRequest request,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        BranchResponseDto created = branchService.createBranch(request, currentAdmin);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Branch created successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<BranchResponseDto>> updateBranch(
            @PathVariable Long id,
            @Valid @RequestBody CreateBranchRequest request,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Branch updated", branchService.updateBranch(id, request, currentAdmin))
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteBranch(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        branchService.deleteBranch(id, currentAdmin);
        return ResponseEntity.ok(ApiResponse.ok("Branch deleted", null));
    }

    @PatchMapping("/{branchId}/assign-provider/{providerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<BranchResponseDto>> assignProvider(
            @PathVariable Long branchId,
            @PathVariable Long providerId,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Provider assigned to branch",
                        branchService.assignProviderToBranch(branchId, providerId, currentAdmin))
        );
    }
}
