package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.payment.PromoCouponDto;
import com.team9.appointment.dto.payment.SavePromoCouponRequest;
import com.team9.appointment.dto.payment.ValidateCouponResponseDto;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.PromoCouponService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coupons")
public class PromoCouponController {

    private final PromoCouponService couponService;

    public PromoCouponController(PromoCouponService couponService) {
        this.couponService = couponService;
    }

    @GetMapping("/active")
    public ResponseEntity<ApiResponse<List<PromoCouponDto>>> listActiveCoupons() {
        return ResponseEntity.ok(ApiResponse.ok("Active promo coupons fetched", couponService.listActivePublicCoupons()));
    }

    @GetMapping("/validate")
    public ResponseEntity<ApiResponse<ValidateCouponResponseDto>> validateCoupon(
            @RequestParam String code,
            @RequestParam(required = false) BigDecimal amount
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Promo code applied!", couponService.validateCoupon(code, amount)));
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<PromoCouponDto>>> listAllCoupons() {
        return ResponseEntity.ok(ApiResponse.ok("All coupons fetched", couponService.listAllCoupons()));
    }

    @PostMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PromoCouponDto>> createCoupon(
            @Valid @RequestBody SavePromoCouponRequest request,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        PromoCouponDto created = couponService.createCoupon(request, currentAdmin);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Promo coupon created", created));
    }

    @PatchMapping("/admin/{couponId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PromoCouponDto>> toggleCoupon(
            @PathVariable Long couponId,
            @RequestBody Map<String, Boolean> body,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        boolean active = Boolean.TRUE.equals(body.get("isActive"));
        return ResponseEntity.ok(
                ApiResponse.ok("Coupon status updated", couponService.toggleCouponStatus(couponId, active, currentAdmin))
        );
    }
}
