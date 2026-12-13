package com.team9.appointment.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class NoShowPolicyRequest {

    @NotNull
    @Min(1)
    @Max(20)
    private Integer noShowRestrictionThreshold;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer maxActiveBookingsWhenRestricted;

    @NotNull
    private Boolean enforceActiveBookingCap;

    @Min(0)
    @Max(168)
    private Integer fullRefundHoursThreshold;

    @Min(0)
    @Max(100)
    private Integer lateRefundPercent;

    public Integer getNoShowRestrictionThreshold() {
        return noShowRestrictionThreshold;
    }

    public void setNoShowRestrictionThreshold(Integer noShowRestrictionThreshold) {
        this.noShowRestrictionThreshold = noShowRestrictionThreshold;
    }

    public Integer getMaxActiveBookingsWhenRestricted() {
        return maxActiveBookingsWhenRestricted;
    }

    public void setMaxActiveBookingsWhenRestricted(Integer maxActiveBookingsWhenRestricted) {
        this.maxActiveBookingsWhenRestricted = maxActiveBookingsWhenRestricted;
    }

    public Boolean getEnforceActiveBookingCap() {
        return enforceActiveBookingCap;
    }

    public void setEnforceActiveBookingCap(Boolean enforceActiveBookingCap) {
        this.enforceActiveBookingCap = enforceActiveBookingCap;
    }

    public Integer getFullRefundHoursThreshold() {
        return fullRefundHoursThreshold;
    }

    public void setFullRefundHoursThreshold(Integer fullRefundHoursThreshold) {
        this.fullRefundHoursThreshold = fullRefundHoursThreshold;
    }

    public Integer getLateRefundPercent() {
        return lateRefundPercent;
    }

    public void setLateRefundPercent(Integer lateRefundPercent) {
        this.lateRefundPercent = lateRefundPercent;
    }
}
