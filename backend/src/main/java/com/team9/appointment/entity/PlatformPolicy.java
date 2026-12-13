package com.team9.appointment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "platform_policies")
public class PlatformPolicy {

    public static final Long DEFAULT_ID = 1L;

    @Id
    private Long id = DEFAULT_ID;

    @Column(name = "no_show_restriction_threshold", nullable = false)
    private Integer noShowRestrictionThreshold = 3;

    @Column(name = "max_active_bookings_when_restricted", nullable = false)
    private Integer maxActiveBookingsWhenRestricted = 1;

    @Column(name = "enforce_active_booking_cap", nullable = false)
    private Boolean enforceActiveBookingCap = true;

    @Column(name = "full_refund_hours_threshold")
    private Integer fullRefundHoursThreshold = 24;

    @Column(name = "late_refund_percent")
    private Integer lateRefundPercent = 50;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Integer getFullRefundHoursThreshold() {
        return fullRefundHoursThreshold != null ? fullRefundHoursThreshold : 24;
    }

    public void setFullRefundHoursThreshold(Integer fullRefundHoursThreshold) {
        this.fullRefundHoursThreshold = fullRefundHoursThreshold != null ? fullRefundHoursThreshold : 24;
    }

    public Integer getLateRefundPercent() {
        return lateRefundPercent != null ? lateRefundPercent : 50;
    }

    public void setLateRefundPercent(Integer lateRefundPercent) {
        this.lateRefundPercent = lateRefundPercent != null ? lateRefundPercent : 50;
    }
}
