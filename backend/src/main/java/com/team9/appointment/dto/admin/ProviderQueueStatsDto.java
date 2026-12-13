package com.team9.appointment.dto.admin;

public class ProviderQueueStatsDto {

    private Long providerId;
    private String providerName;
    private String specialization;
    private boolean available;
    private int activeQueueCount;
    private int checkedInCount;
    private Integer currentlyServingToken;
    private String currentlyServingTokenCode;
    private int completedToday;
    private int effectiveServiceMinutes;
    private int estimatedQueueWaitMinutes;

    public Long getProviderId() {
        return providerId;
    }

    public void setProviderId(Long providerId) {
        this.providerId = providerId;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public int getActiveQueueCount() {
        return activeQueueCount;
    }

    public void setActiveQueueCount(int activeQueueCount) {
        this.activeQueueCount = activeQueueCount;
    }

    public int getCheckedInCount() {
        return checkedInCount;
    }

    public void setCheckedInCount(int checkedInCount) {
        this.checkedInCount = checkedInCount;
    }

    public Integer getCurrentlyServingToken() {
        return currentlyServingToken;
    }

    public void setCurrentlyServingToken(Integer currentlyServingToken) {
        this.currentlyServingToken = currentlyServingToken;
    }

    public String getCurrentlyServingTokenCode() {
        return currentlyServingTokenCode;
    }

    public void setCurrentlyServingTokenCode(String currentlyServingTokenCode) {
        this.currentlyServingTokenCode = currentlyServingTokenCode;
    }

    public int getCompletedToday() {
        return completedToday;
    }

    public void setCompletedToday(int completedToday) {
        this.completedToday = completedToday;
    }

    public int getEffectiveServiceMinutes() {
        return effectiveServiceMinutes;
    }

    public void setEffectiveServiceMinutes(int effectiveServiceMinutes) {
        this.effectiveServiceMinutes = effectiveServiceMinutes;
    }

    public int getEstimatedQueueWaitMinutes() {
        return estimatedQueueWaitMinutes;
    }

    public void setEstimatedQueueWaitMinutes(int estimatedQueueWaitMinutes) {
        this.estimatedQueueWaitMinutes = estimatedQueueWaitMinutes;
    }
}
