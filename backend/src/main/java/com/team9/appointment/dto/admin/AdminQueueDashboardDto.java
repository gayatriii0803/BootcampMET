package com.team9.appointment.dto.admin;

import java.time.LocalDateTime;
import java.util.List;

public class AdminQueueDashboardDto {

    private long totalActiveQueues;
    private long currentlyServingCount;
    private long totalCheckedIn;
    private long completedToday;
    private double averageWaitingMinutes;
    private LocalDateTime lastUpdatedAt;
    private List<ProviderQueueStatsDto> providerStats;

    public long getTotalActiveQueues() {
        return totalActiveQueues;
    }

    public void setTotalActiveQueues(long totalActiveQueues) {
        this.totalActiveQueues = totalActiveQueues;
    }

    public long getCurrentlyServingCount() {
        return currentlyServingCount;
    }

    public void setCurrentlyServingCount(long currentlyServingCount) {
        this.currentlyServingCount = currentlyServingCount;
    }

    public long getTotalCheckedIn() {
        return totalCheckedIn;
    }

    public void setTotalCheckedIn(long totalCheckedIn) {
        this.totalCheckedIn = totalCheckedIn;
    }

    public long getCompletedToday() {
        return completedToday;
    }

    public void setCompletedToday(long completedToday) {
        this.completedToday = completedToday;
    }

    public double getAverageWaitingMinutes() {
        return averageWaitingMinutes;
    }

    public void setAverageWaitingMinutes(double averageWaitingMinutes) {
        this.averageWaitingMinutes = averageWaitingMinutes;
    }

    public LocalDateTime getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }

    public List<ProviderQueueStatsDto> getProviderStats() {
        return providerStats;
    }

    public void setProviderStats(List<ProviderQueueStatsDto> providerStats) {
        this.providerStats = providerStats;
    }
}
