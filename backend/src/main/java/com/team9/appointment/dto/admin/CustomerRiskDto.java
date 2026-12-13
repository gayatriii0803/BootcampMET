package com.team9.appointment.dto.admin;

import java.util.List;

public class CustomerRiskDto {

    private Long userId;
    private String fullName;
    private String email;
    private int totalAppointments;
    private int completedCount;
    private int noShowCount;
    private int cancelledCount;
    private double noShowRatePercent;
    private int riskScore;
    private String riskLevel;
    private List<String> riskFactors;
    private boolean bookingRestricted;
    private String restrictionReason;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public int getTotalAppointments() {
        return totalAppointments;
    }

    public void setTotalAppointments(int totalAppointments) {
        this.totalAppointments = totalAppointments;
    }

    public int getCompletedCount() {
        return completedCount;
    }

    public void setCompletedCount(int completedCount) {
        this.completedCount = completedCount;
    }

    public int getNoShowCount() {
        return noShowCount;
    }

    public void setNoShowCount(int noShowCount) {
        this.noShowCount = noShowCount;
    }

    public int getCancelledCount() {
        return cancelledCount;
    }

    public void setCancelledCount(int cancelledCount) {
        this.cancelledCount = cancelledCount;
    }

    public double getNoShowRatePercent() {
        return noShowRatePercent;
    }

    public void setNoShowRatePercent(double noShowRatePercent) {
        this.noShowRatePercent = noShowRatePercent;
    }

    public int getRiskScore() {
        return riskScore;
    }

    public void setRiskScore(int riskScore) {
        this.riskScore = riskScore;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public List<String> getRiskFactors() {
        return riskFactors;
    }

    public void setRiskFactors(List<String> riskFactors) {
        this.riskFactors = riskFactors;
    }

    public boolean isBookingRestricted() {
        return bookingRestricted;
    }

    public void setBookingRestricted(boolean bookingRestricted) {
        this.bookingRestricted = bookingRestricted;
    }

    public String getRestrictionReason() {
        return restrictionReason;
    }

    public void setRestrictionReason(String restrictionReason) {
        this.restrictionReason = restrictionReason;
    }
}
