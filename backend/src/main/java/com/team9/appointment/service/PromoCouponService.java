package com.team9.appointment.service;

import com.team9.appointment.dto.payment.PromoCouponDto;
import com.team9.appointment.dto.payment.SavePromoCouponRequest;
import com.team9.appointment.dto.payment.ValidateCouponResponseDto;
import com.team9.appointment.entity.PromoCoupon;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.PromoCouponRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromoCouponService {

    private final PromoCouponRepository couponRepository;
    private final AuditLogService auditLogService;

    public PromoCouponService(PromoCouponRepository couponRepository, AuditLogService auditLogService) {
        this.couponRepository = couponRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<PromoCouponDto> listAllCoupons() {
        return couponRepository.findAllByOrderByIdDesc().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<PromoCouponDto> listActivePublicCoupons() {
        LocalDate today = LocalDate.now();
        return couponRepository.findAllByOrderByIdDesc().stream()
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()))
                .filter(c -> c.getValidUntil() == null || !c.getValidUntil().isBefore(today))
                .filter(c -> c.getUsageLimit() == null || c.getUsedCount() < c.getUsageLimit())
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public PromoCouponDto createCoupon(SavePromoCouponRequest request, CustomUserDetails actor) {
        String code = request.getCode().trim().toUpperCase();
        if (couponRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Promo coupon code '" + code + "' already exists");
        }
        PromoCoupon coupon = new PromoCoupon();
        coupon.setCode(code);
        coupon.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        coupon.setDiscountPercent(request.getDiscountPercent());
        coupon.setMaxDiscountAmount(request.getMaxDiscountAmount());
        coupon.setValidUntil(request.getValidUntil());
        coupon.setUsageLimit(request.getUsageLimit());
        coupon.setIsActive(true);
        coupon.setUsedCount(0);
        PromoCoupon saved = couponRepository.save(coupon);

        if (auditLogService != null && actor != null) {
            auditLogService.log(actor, "COUPON_CREATED", "COUPON", saved.getId(), saved.getCode(),
                    "Created promo code " + saved.getCode() + " (" + saved.getDiscountPercent() + "% off)");
        }
        return toDto(saved);
    }

    @Transactional
    public PromoCouponDto toggleCouponStatus(Long couponId, boolean active, CustomUserDetails actor) {
        PromoCoupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new ResourceNotFoundException("Promo coupon not found"));
        coupon.setIsActive(active);
        PromoCoupon saved = couponRepository.save(coupon);
        if (auditLogService != null && actor != null) {
            auditLogService.log(actor, "COUPON_TOGGLED", "COUPON", saved.getId(), saved.getCode(),
                    "Set active=" + active + " for coupon " + saved.getCode());
        }
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public ValidateCouponResponseDto validateCoupon(String code, BigDecimal originalAmount) {
        if (code == null || code.trim().isEmpty()) {
            throw new BadRequestException("Promo coupon code is required");
        }
        PromoCoupon coupon = couponRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Promo code '" + code.trim().toUpperCase() + "' is not valid"));

        validateCouponUsable(coupon);

        BigDecimal base = originalAmount != null && originalAmount.compareTo(BigDecimal.ZERO) > 0
                ? originalAmount
                : new BigDecimal("500.00");
        BigDecimal discount = computeDiscountAmount(coupon, base);
        BigDecimal finalAmt = base.subtract(discount).max(BigDecimal.ZERO);

        ValidateCouponResponseDto dto = new ValidateCouponResponseDto();
        dto.setCode(coupon.getCode());
        dto.setDescription(coupon.getDescription());
        dto.setDiscountPercent(coupon.getDiscountPercent());
        dto.setOriginalAmount(base);
        dto.setDiscountAmount(discount);
        dto.setFinalAmount(finalAmt);
        return dto;
    }

    public static void validateCouponUsable(PromoCoupon coupon) {
        if (!Boolean.TRUE.equals(coupon.getIsActive())) {
            throw new ConflictException("Promo code " + coupon.getCode() + " is currently inactive");
        }
        if (coupon.getValidUntil() != null && coupon.getValidUntil().isBefore(LocalDate.now())) {
            throw new ConflictException("Promo code " + coupon.getCode() + " expired on " + coupon.getValidUntil());
        }
        if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
            throw new ConflictException("Promo code " + coupon.getCode() + " has reached its usage limit");
        }
    }

    public static BigDecimal computeDiscountAmount(PromoCoupon coupon, BigDecimal baseAmount) {
        if (baseAmount == null || baseAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal raw = baseAmount
                .multiply(BigDecimal.valueOf(coupon.getDiscountPercent()))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        if (coupon.getMaxDiscountAmount() != null && raw.compareTo(coupon.getMaxDiscountAmount()) > 0) {
            raw = coupon.getMaxDiscountAmount();
        }
        return raw.min(baseAmount);
    }

    private PromoCouponDto toDto(PromoCoupon c) {
        PromoCouponDto dto = new PromoCouponDto();
        dto.setId(c.getId());
        dto.setCode(c.getCode());
        dto.setDescription(c.getDescription());
        dto.setDiscountPercent(c.getDiscountPercent());
        dto.setMaxDiscountAmount(c.getMaxDiscountAmount());
        dto.setValidUntil(c.getValidUntil());
        dto.setUsageLimit(c.getUsageLimit());
        dto.setUsedCount(c.getUsedCount());
        dto.setIsActive(c.getIsActive());
        return dto;
    }
}
