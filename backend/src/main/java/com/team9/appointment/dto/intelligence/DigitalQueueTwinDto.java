package com.team9.appointment.dto.intelligence;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class DigitalQueueTwinDto {

    private LocalDate date;
    private int activeQueuesCount;
    private int totalWaitingUsers;
    private int currentlyServingCount;
    private int availableProvidersCount;
    private int busyProvidersCount;
    private int averageWaitMinutes;
    private String overallCongestion;
    private String predictedPeakWindow;
    private LocalDateTime lastUpdatedAt;
    private List<ProviderQueueLane> lanes;

    public static class ProviderQueueLane {
        private Long providerId;
        private String providerName;
        private String specialization;
        private Long branchId;
        private String branchName;
        private String branchCity;
        private Boolean isAvailable;
        private String operationalState; // SERVING, WAITING_READY, IDLE, PAUSED
        private String currentlyServingTokenCode;
        private String nextTokenCode;
        private List<String> waitingTokenCodes;
        private int waitingCount;
        private int totalActiveInLane;
        private int effectiveServiceMinutes;
        private int estimatedLaneWaitMinutes;
        private String congestionLevel; // LOW, MODERATE, HIGH
        private int occupancyPct;
        private String announcementText;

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

        public Long getBranchId() {
            return branchId;
        }

        public void setBranchId(Long branchId) {
            this.branchId = branchId;
        }

        public String getBranchName() {
            return branchName;
        }

        public void setBranchName(String branchName) {
            this.branchName = branchName;
        }

        public String getBranchCity() {
            return branchCity;
        }

        public void setBranchCity(String branchCity) {
            this.branchCity = branchCity;
        }

        public Boolean getIsAvailable() {
            return isAvailable;
        }

        public void setIsAvailable(Boolean isAvailable) {
            this.isAvailable = isAvailable;
        }

        public String getOperationalState() {
            return operationalState;
        }

        public void setOperationalState(String operationalState) {
            this.operationalState = operationalState;
        }

        public String getCurrentlyServingTokenCode() {
            return currentlyServingTokenCode;
        }

        public void setCurrentlyServingTokenCode(String currentlyServingTokenCode) {
            this.currentlyServingTokenCode = currentlyServingTokenCode;
        }

        public String getNextTokenCode() {
            return nextTokenCode;
        }

        public void setNextTokenCode(String nextTokenCode) {
            this.nextTokenCode = nextTokenCode;
        }

        public List<String> getWaitingTokenCodes() {
            return waitingTokenCodes;
        }

        public void setWaitingTokenCodes(List<String> waitingTokenCodes) {
            this.waitingTokenCodes = waitingTokenCodes;
        }

        public int getWaitingCount() {
            return waitingCount;
        }

        public void setWaitingCount(int waitingCount) {
            this.waitingCount = waitingCount;
        }

        public int getTotalActiveInLane() {
            return totalActiveInLane;
        }

        public void setTotalActiveInLane(int totalActiveInLane) {
            this.totalActiveInLane = totalActiveInLane;
        }

        public int getEffectiveServiceMinutes() {
            return effectiveServiceMinutes;
        }

        public void setEffectiveServiceMinutes(int effectiveServiceMinutes) {
            this.effectiveServiceMinutes = effectiveServiceMinutes;
        }

        public int getEstimatedLaneWaitMinutes() {
            return estimatedLaneWaitMinutes;
        }

        public void setEstimatedLaneWaitMinutes(int estimatedLaneWaitMinutes) {
            this.estimatedLaneWaitMinutes = estimatedLaneWaitMinutes;
        }

        public String getCongestionLevel() {
            return congestionLevel;
        }

        public void setCongestionLevel(String congestionLevel) {
            this.congestionLevel = congestionLevel;
        }

        public int getOccupancyPct() {
            return occupancyPct;
        }

        public void setOccupancyPct(int occupancyPct) {
            this.occupancyPct = occupancyPct;
        }

        public String getAnnouncementText() {
            return announcementText;
        }

        public void setAnnouncementText(String announcementText) {
            this.announcementText = announcementText;
        }
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public int getActiveQueuesCount() {
        return activeQueuesCount;
    }

    public void setActiveQueuesCount(int activeQueuesCount) {
        this.activeQueuesCount = activeQueuesCount;
    }

    public int getTotalWaitingUsers() {
        return totalWaitingUsers;
    }

    public void setTotalWaitingUsers(int totalWaitingUsers) {
        this.totalWaitingUsers = totalWaitingUsers;
    }

    public int getCurrentlyServingCount() {
        return currentlyServingCount;
    }

    public void setCurrentlyServingCount(int currentlyServingCount) {
        this.currentlyServingCount = currentlyServingCount;
    }

    public int getAvailableProvidersCount() {
        return availableProvidersCount;
    }

    public void setAvailableProvidersCount(int availableProvidersCount) {
        this.availableProvidersCount = availableProvidersCount;
    }

    public int getBusyProvidersCount() {
        return busyProvidersCount;
    }

    public void setBusyProvidersCount(int busyProvidersCount) {
        this.busyProvidersCount = busyProvidersCount;
    }

    public int getAverageWaitMinutes() {
        return averageWaitMinutes;
    }

    public void setAverageWaitMinutes(int averageWaitMinutes) {
        this.averageWaitMinutes = averageWaitMinutes;
    }

    public String getOverallCongestion() {
        return overallCongestion;
    }

    public void setOverallCongestion(String overallCongestion) {
        this.overallCongestion = overallCongestion;
    }

    public String getPredictedPeakWindow() {
        return predictedPeakWindow;
    }

    public void setPredictedPeakWindow(String predictedPeakWindow) {
        this.predictedPeakWindow = predictedPeakWindow;
    }

    public LocalDateTime getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }

    public List<ProviderQueueLane> getLanes() {
        return lanes;
    }

    public void setLanes(List<ProviderQueueLane> lanes) {
        this.lanes = lanes;
    }
}
