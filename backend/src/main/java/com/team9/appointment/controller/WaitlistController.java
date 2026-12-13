package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.waitlist.JoinWaitlistRequest;
import com.team9.appointment.dto.waitlist.WaitlistResponseDto;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.WaitlistService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/waitlist")
public class WaitlistController {

    private final WaitlistService waitlistService;

    public WaitlistController(WaitlistService waitlistService) {
        this.waitlistService = waitlistService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<WaitlistResponseDto>> joinWaitlist(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody JoinWaitlistRequest request
    ) {
        WaitlistResponseDto joined = waitlistService.joinWaitingList(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Joined waiting list", joined));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<List<WaitlistResponseDto>>> getMyWaitlist(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Waiting list fetched", waitlistService.getMyWaitlist(currentUser.getId()))
        );
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<AppointmentResponseDto>> acceptOffer(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        AppointmentResponseDto booked = waitlistService.acceptWaitlistOffer(id, currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok("Waitlist slot accepted and appointment confirmed!", booked));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<WaitlistResponseDto>> rejectOffer(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Offer declined and passed to next waiting customer",
                        waitlistService.rejectWaitlistOffer(id, currentUser.getId()))
        );
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<WaitlistResponseDto>> cancelWaitlist(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Waiting list entry cancelled", waitlistService.cancelWaitlistEntry(id, currentUser.getId()))
        );
    }
}
