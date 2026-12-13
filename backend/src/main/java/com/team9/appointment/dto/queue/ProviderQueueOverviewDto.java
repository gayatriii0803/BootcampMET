package com.team9.appointment.dto.queue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class ProviderQueueOverviewDto {

    private Long providerId;
    private String providerName;
    private String specialization;
    private LocalDate date;
    private Integer avgServiceMinutes;
    private Integer effectiveServiceMinutes;
    private Boolean providerAvailable;
    private Boolean queuePaused;
    private String queuePauseMessage;
    private Integer currentlyServingToken;
    private String currentlyServingTokenCode;
    private int totalInQueue;
    private int waitingCount;
    private int checkedInCount;
    private int completedCount;
    private LocalDateTime lastUpdatedAt;
    private List<QueueEntryDto> activeQueue;
    private List<QueueEntryDto> finishedEntries;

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

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public Integer getAvgServiceMinutes() {
        return avgServiceMinutes;
    }

    public void setAvgServiceMinutes(Integer avgServiceMinutes) {
        this.avgServiceMinutes = avgServiceMinutes;
    }

    public Integer getCurrentlyServingToken() {
        return currentlyServingToken;
    }

    public void setCurrentlyServingToken(Integer currentlyServingToken) {
        this.currentlyServingToken = currentlyServingToken;
    }

    public int getTotalInQueue() {
        return totalInQueue;
    }

    public void setTotalInQueue(int totalInQueue) {
        this.totalInQueue = totalInQueue;
    }

    public int getCompletedCount() {
        return completedCount;
    }

    public void setCompletedCount(int completedCount) {
        this.completedCount = completedCount;
    }

    public List<QueueEntryDto> getActiveQueue() {
        return activeQueue;
    }

    public void setActiveQueue(List<QueueEntryDto> activeQueue) {
        this.activeQueue = activeQueue;
    }

    public List<QueueEntryDto> getFinishedEntries() {
        return finishedEntries;
    }

    public void setFinishedEntries(List<QueueEntryDto> finishedEntries) {
        this.finishedEntries = finishedEntries;
    }

    public Integer getEffectiveServiceMinutes() {
        return effectiveServiceMinutes;
    }

    public void setEffectiveServiceMinutes(Integer effectiveServiceMinutes) {
        this.effectiveServiceMinutes = effectiveServiceMinutes;
    }

    public Boolean getProviderAvailable() {
        return providerAvailable;
    }

    public void setProviderAvailable(Boolean providerAvailable) {
        this.providerAvailable = providerAvailable;
    }

    public String getCurrentlyServingTokenCode() {
        return currentlyServingTokenCode;
    }

    public void setCurrentlyServingTokenCode(String currentlyServingTokenCode) {
        this.currentlyServingTokenCode = currentlyServingTokenCode;
    }

    public int getWaitingCount() {
        return waitingCount;
    }

    public void setWaitingCount(int waitingCount) {
        this.waitingCount = waitingCount;
    }

    public int getCheckedInCount() {
        return checkedInCount;
    }

    public void setCheckedInCount(int checkedInCount) {
        this.checkedInCount = checkedInCount;
    }

    public LocalDateTime getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }

    public Boolean getQueuePaused() {
        return queuePaused;
    }

    public void setQueuePaused(Boolean queuePaused) {
        this.queuePaused = queuePaused;
    }

    public String getQueuePauseMessage() {
        return queuePauseMessage;
    }

    public void setQueuePauseMessage(String queuePauseMessage) {
        this.queuePauseMessage = queuePauseMessage;
    }
}
