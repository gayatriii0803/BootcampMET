package com.team9.appointment.dto.admin;

import java.util.List;

public class NoShowAnalyticsDto {

    private long totalAppointments;
    private long totalNoShows;
    private double overallNoShowRate;
    private long highRiskCustomerCount;
    private long mediumRiskCustomerCount;
    private long restrictedCustomerCount;
    private int noShowRestrictionThreshold;
    private int maxActiveBookingsWhenRestricted;
    private boolean enforceActiveBookingCap;
    private int fullRefundHoursThreshold = 24;
    private int lateRefundPercent = 50;
    private List<CustomerRiskDto> customerRisks;

    public long getTotalAppointments() {
        return totalAppointments;
    }

    public void setTotalAppointments(long totalAppointments) {
        this.totalAppointments = totalAppointments;
    }

    public long getTotalNoShows() {
        return totalNoShows;
    }

    public void setTotalNoShows(long totalNoShows) {
        this.totalNoShows = totalNoShows;
    }

    public double getOverallNoShowRate() {
        return overallNoShowRate;
    }

    public void setOverallNoShowRate(double overallNoShowRate) {
        this.overallNoShowRate = overallNoShowRate;
    }

    public long getHighRiskCustomerCount() {
        return highRiskCustomerCount;
    }

    public void setHighRiskCustomerCount(long highRiskCustomerCount) {
        this.highRiskCustomerCount = highRiskCustomerCount;
    }

    public long getMediumRiskCustomerCount() {
        return mediumRiskCustomerCount;
    }

    public void setMediumRiskCustomerCount(long mediumRiskCustomerCount) {
        this.mediumRiskCustomerCount = mediumRiskCustomerCount;
    }

    public long getRestrictedCustomerCount() {
        return restrictedCustomerCount;
    }

    public void setRestrictedCustomerCount(long restrictedCustomerCount) {
        this.restrictedCustomerCount = restrictedCustomerCount;
    }

    public int getNoShowRestrictionThreshold() {
        return noShowRestrictionThreshold;
    }

    public void setNoShowRestrictionThreshold(int noShowRestrictionThreshold) {
        this.noShowRestrictionThreshold = noShowRestrictionThreshold;
    }

    public int getMaxActiveBookingsWhenRestricted() {
        return maxActiveBookingsWhenRestricted;
    }

    public void setMaxActiveBookingsWhenRestricted(int maxActiveBookingsWhenRestricted) {
        this.maxActiveBookingsWhenRestricted = maxActiveBookingsWhenRestricted;
    }

    public boolean isEnforceActiveBookingCap() {
        return enforceActiveBookingCap;
    }

    public void setEnforceActiveBookingCap(boolean enforceActiveBookingCap) {
        this.enforceActiveBookingCap = enforceActiveBookingCap;
    }

    public List<CustomerRiskDto> getCustomerRisks() {
        return customerRisks;
    }

    public void setCustomerRisks(List<CustomerRiskDto> customerRisks) {
        this.customerRisks = customerRisks;
    }

    public int getFullRefundHoursThreshold() {
        return fullRefundHoursThreshold;
    }

    public void setFullRefundHoursThreshold(int fullRefundHoursThreshold) {
        this.fullRefundHoursThreshold = fullRefundHoursThreshold;
    }

    public int getLateRefundPercent() {
        return lateRefundPercent;
    }

    public void setLateRefundPercent(int lateRefundPercent) {
        this.lateRefundPercent = lateRefundPercent;
    }
}
