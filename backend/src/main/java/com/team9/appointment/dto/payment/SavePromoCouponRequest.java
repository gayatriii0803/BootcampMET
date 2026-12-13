package com.team9.appointment.dto.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public class SavePromoCouponRequest {

    @NotBlank(message = "Coupon code is required")
    @Size(min = 3, max = 40, message = "Coupon code must be 3-40 characters")
    private String code;

    @Size(max = 200)
    private String description;

    @NotNull
    @Min(value = 1, message = "Discount must be at least 1%")
    @Max(value = 90, message = "Discount cannot exceed 90%")
    private Integer discountPercent = 15;

    @DecimalMin(value = "0.00")
    private BigDecimal maxDiscountAmount;

    private LocalDate validUntil;

    @Min(1)
    private Integer usageLimit;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getDiscountPercent() {
        return discountPercent;
    }

    public void setDiscountPercent(Integer discountPercent) {
        this.discountPercent = discountPercent;
    }

    public BigDecimal getMaxDiscountAmount() {
        return maxDiscountAmount;
    }

    public void setMaxDiscountAmount(BigDecimal maxDiscountAmount) {
        this.maxDiscountAmount = maxDiscountAmount;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public void setValidUntil(LocalDate validUntil) {
        this.validUntil = validUntil;
    }

    public Integer getUsageLimit() {
        return usageLimit;
    }

    public void setUsageLimit(Integer usageLimit) {
        this.usageLimit = usageLimit;
    }
}
