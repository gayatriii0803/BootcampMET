package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.loyalty.LoyaltyOverviewDto;
import com.team9.appointment.dto.loyalty.UpdateLoyaltyRulesRequest;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.LoyaltyService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/loyalty")
public class LoyaltyController {

    private final LoyaltyService loyaltyService;

    public LoyaltyController(LoyaltyService loyaltyService) {
        this.loyaltyService = loyaltyService;
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<LoyaltyOverviewDto>> getMyLoyalty(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Loyalty overview fetched", loyaltyService.getCustomerOverview(currentUser.getId())));
    }

    @PostMapping("/redeem")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<LoyaltyOverviewDto>> redeemReward(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Reward redeemed successfully!", loyaltyService.redeemReward(currentUser.getId())));
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<LoyaltyOverviewDto>> getAdminOverview() {
        return ResponseEntity.ok(ApiResponse.ok("Admin loyalty overview fetched", loyaltyService.getAdminLoyaltyOverview()));
    }

    @PutMapping("/admin/rules")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<LoyaltyOverviewDto>> updateRules(
            @Valid @RequestBody UpdateLoyaltyRulesRequest request,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Loyalty rules updated", loyaltyService.updateRules(request, currentAdmin)));
    }

    @PostMapping("/admin/adjust")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> adminAdjust(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        if (body == null || body.get("userId") == null || body.get("pointsDelta") == null) {
            throw new BadRequestException("userId and pointsDelta are required");
        }
        Long userId;
        int pointsDelta;
        try {
            userId = Long.valueOf(String.valueOf(body.get("userId")));
            pointsDelta = Integer.parseInt(String.valueOf(body.get("pointsDelta")));
        } catch (NumberFormatException ex) {
            throw new BadRequestException("userId and pointsDelta must be valid numbers");
        }
        String reason = body.get("reason") != null ? String.valueOf(body.get("reason")) : "Admin adjustment";
        loyaltyService.adminAdjustPoints(userId, pointsDelta, reason, currentAdmin);
        return ResponseEntity.ok(ApiResponse.ok("Loyalty points adjusted", null));
    }
}
