package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.provider.CreateProviderBreakRequest;
import com.team9.appointment.dto.provider.CreateProviderHolidayRequest;
import com.team9.appointment.dto.provider.CreateProviderLeaveRequest;
import com.team9.appointment.dto.provider.ProviderBreakDto;
import com.team9.appointment.dto.provider.ProviderHolidayDto;
import com.team9.appointment.dto.provider.ProviderLeaveResponseDto;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.dto.provider.ProviderServiceOfferingDto;
import com.team9.appointment.dto.provider.SaveServiceOfferingRequest;
import com.team9.appointment.dto.provider.UpdateProviderProfileRequest;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.ProviderLeaveService;
import com.team9.appointment.service.ProviderService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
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
@RequestMapping("/api/providers")
public class ProviderController {

    private final ProviderService providerService;
    private final ProviderLeaveService providerLeaveService;

    public ProviderController(
            ProviderService providerService,
            ProviderLeaveService providerLeaveService
    ) {
        this.providerService = providerService;
        this.providerLeaveService = providerLeaveService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProviderResponseDto>>> listProviders(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) Long branchId,
            @RequestParam(defaultValue = "false") boolean availableOnly
    ) {
        List<ProviderResponseDto> providers = providerService.searchProvidersByBranch(
                q, department, branchId, availableOnly
        );
        return ResponseEntity.ok(ApiResponse.ok("Providers fetched successfully", providers));
    }

    @GetMapping("/departments")
    public ResponseEntity<ApiResponse<List<String>>> listDepartments() {
        return ResponseEntity.ok(ApiResponse.ok("Departments fetched", providerService.getDepartments()));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderResponseDto>> getMyProfile(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Provider profile fetched", providerService.getMyProfile(currentUser.getId())));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderResponseDto>> updateMyProfile(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UpdateProviderProfileRequest request
    ) {
        ProviderResponseDto updated = providerService.updateMyProfile(currentUser.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Provider profile updated", updated));
    }

    @PostMapping("/me/breaks")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderBreakDto>> addBreak(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CreateProviderBreakRequest request
    ) {
        ProviderBreakDto created = providerService.addBreak(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Break added to schedule", created));
    }

    @DeleteMapping("/me/breaks/{breakId}")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<Void>> deleteBreak(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long breakId
    ) {
        providerService.deleteBreak(currentUser.getId(), breakId);
        return ResponseEntity.ok(ApiResponse.ok("Break removed", null));
    }

    @PostMapping("/me/holidays")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderHolidayDto>> addHoliday(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CreateProviderHolidayRequest request
    ) {
        ProviderHolidayDto created = providerService.addHoliday(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Holiday marked on calendar", created));
    }

    @DeleteMapping("/me/holidays/{holidayId}")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<Void>> deleteHoliday(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long holidayId
    ) {
        providerService.deleteHoliday(currentUser.getId(), holidayId);
        return ResponseEntity.ok(ApiResponse.ok("Holiday removed", null));
    }

    @GetMapping("/me/leaves")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<List<ProviderLeaveResponseDto>>> getMyLeaves(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Provider leaves fetched", providerLeaveService.getMyLeaves(currentUser.getId()))
        );
    }

    @PostMapping("/me/leaves")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderLeaveResponseDto>> applyLeave(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CreateProviderLeaveRequest request
    ) {
        ProviderLeaveResponseDto created = providerLeaveService.applyLeave(currentUser.getId(), request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Leave recorded and affected customers notified", created));
    }

    @DeleteMapping("/me/leaves/{leaveId}")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<Void>> cancelLeave(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long leaveId
    ) {
        providerLeaveService.cancelLeave(currentUser.getId(), leaveId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Leave cancelled and schedule re-opened", null));
    }

    @GetMapping("/me/services")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<List<ProviderServiceOfferingDto>>> getMyServices(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Provider service catalog fetched", providerService.getMyServices(currentUser.getId())));
    }

    @PostMapping("/me/services")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderServiceOfferingDto>> addServiceOffering(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody SaveServiceOfferingRequest request
    ) {
        ProviderServiceOfferingDto created = providerService.addServiceOffering(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Service added to catalog", created));
    }

    @PutMapping("/me/services/{serviceId}")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderServiceOfferingDto>> updateServiceOffering(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long serviceId,
            @Valid @RequestBody SaveServiceOfferingRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Service updated",
                providerService.updateServiceOffering(currentUser.getId(), serviceId, request)
        ));
    }

    @PatchMapping("/me/services/{serviceId}/status")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<Void>> toggleServiceOffering(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long serviceId,
            @RequestBody Map<String, Boolean> body
    ) {
        boolean active = Boolean.TRUE.equals(body.get("isActive"));
        providerService.toggleServiceOffering(currentUser.getId(), serviceId, active);
        return ResponseEntity.ok(ApiResponse.ok("Service status updated", null));
    }

    @GetMapping("/{id}/services")
    public ResponseEntity<ApiResponse<List<ProviderServiceOfferingDto>>> getProviderServices(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Services fetched", providerService.getServicesForProvider(id)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProviderResponseDto>> getProviderById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Provider fetched", providerService.getProviderById(id)));
    }
}
