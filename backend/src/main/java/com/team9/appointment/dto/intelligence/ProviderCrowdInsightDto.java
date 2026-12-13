package com.team9.appointment.dto.intelligence;

import java.util.List;

public class ProviderCrowdInsightDto {

    private Long providerId;
    private String providerName;
    private String specialization;
    private String departmentOrCategory;
    private Long branchId;
    private String branchName;
    private Boolean isAvailable;
    private Integer avgServiceMinutes;
    private Integer effectiveServiceMinutes;

    // Smart Crowd Prediction
    private String expectedCrowdLevel;
    private int crowdScore;
    private int predictedWaitMinutes;
    private String lessCrowdedRecommendation;
    private List<HourlyCrowdWindow> hourlyWindows;

    // Smart Provider Workload Balancing
    private int activeQueueSize;
    private int todayAppointments;
    private int maxDailyAppointments;
    private long openUpcomingSlots;
    private String workloadLevel;
    private int workloadPct;

    private Long recommendedAlternativeProviderId;
    private String recommendedAlternativeProviderName;
    private String alternativeReason;

    public static class HourlyCrowdWindow {
        private String windowLabel;
        private int startHour;
        private int endHour;
        private String expectedCrowd;
        private int occupancyPct;
        private int historicalBookings;
        private int actualBookedForDate;

        public String getWindowLabel() {
            return windowLabel;
        }

        public void setWindowLabel(String windowLabel) {
            this.windowLabel = windowLabel;
        }

        public int getStartHour() {
            return startHour;
        }

        public void setStartHour(int startHour) {
            this.startHour = startHour;
        }

        public int getEndHour() {
            return endHour;
        }

        public void setEndHour(int endHour) {
            this.endHour = endHour;
        }

        public String getExpectedCrowd() {
            return expectedCrowd;
        }

        public void setExpectedCrowd(String expectedCrowd) {
            this.expectedCrowd = expectedCrowd;
        }

        public int getOccupancyPct() {
            return occupancyPct;
        }

        public void setOccupancyPct(int occupancyPct) {
            this.occupancyPct = occupancyPct;
        }

        public int getHistoricalBookings() {
            return historicalBookings;
        }

        public void setHistoricalBookings(int historicalBookings) {
            this.historicalBookings = historicalBookings;
        }

        public int getActualBookedForDate() {
            return actualBookedForDate;
        }

        public void setActualBookedForDate(int actualBookedForDate) {
            this.actualBookedForDate = actualBookedForDate;
        }
    }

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

    public String getDepartmentOrCategory() {
        return departmentOrCategory;
    }

    public void setDepartmentOrCategory(String departmentOrCategory) {
        this.departmentOrCategory = departmentOrCategory;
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

    public Boolean getIsAvailable() {
        return isAvailable;
    }

    public void setIsAvailable(Boolean isAvailable) {
        this.isAvailable = isAvailable;
    }

    public Integer getAvgServiceMinutes() {
        return avgServiceMinutes;
    }

    public void setAvgServiceMinutes(Integer avgServiceMinutes) {
        this.avgServiceMinutes = avgServiceMinutes;
    }

    public Integer getEffectiveServiceMinutes() {
        return effectiveServiceMinutes;
    }

    public void setEffectiveServiceMinutes(Integer effectiveServiceMinutes) {
        this.effectiveServiceMinutes = effectiveServiceMinutes;
    }

    public String getExpectedCrowdLevel() {
        return expectedCrowdLevel;
    }

    public void setExpectedCrowdLevel(String expectedCrowdLevel) {
        this.expectedCrowdLevel = expectedCrowdLevel;
    }

    public int getCrowdScore() {
        return crowdScore;
    }

    public void setCrowdScore(int crowdScore) {
        this.crowdScore = crowdScore;
    }

    public int getPredictedWaitMinutes() {
        return predictedWaitMinutes;
    }

    public void setPredictedWaitMinutes(int predictedWaitMinutes) {
        this.predictedWaitMinutes = predictedWaitMinutes;
    }

    public String getLessCrowdedRecommendation() {
        return lessCrowdedRecommendation;
    }

    public void setLessCrowdedRecommendation(String lessCrowdedRecommendation) {
        this.lessCrowdedRecommendation = lessCrowdedRecommendation;
    }

    public List<HourlyCrowdWindow> getHourlyWindows() {
        return hourlyWindows;
    }

    public void setHourlyWindows(List<HourlyCrowdWindow> hourlyWindows) {
        this.hourlyWindows = hourlyWindows;
    }

    public int getActiveQueueSize() {
        return activeQueueSize;
    }

    public void setActiveQueueSize(int activeQueueSize) {
        this.activeQueueSize = activeQueueSize;
    }

    public int getTodayAppointments() {
        return todayAppointments;
    }

    public void setTodayAppointments(int todayAppointments) {
        this.todayAppointments = todayAppointments;
    }

    public int getMaxDailyAppointments() {
        return maxDailyAppointments;
    }

    public void setMaxDailyAppointments(int maxDailyAppointments) {
        this.maxDailyAppointments = maxDailyAppointments;
    }

    public long getOpenUpcomingSlots() {
        return openUpcomingSlots;
    }

    public void setOpenUpcomingSlots(long openUpcomingSlots) {
        this.openUpcomingSlots = openUpcomingSlots;
    }

    public String getWorkloadLevel() {
        return workloadLevel;
    }

    public void setWorkloadLevel(String workloadLevel) {
        this.workloadLevel = workloadLevel;
    }

    public int getWorkloadPct() {
        return workloadPct;
    }

    public void setWorkloadPct(int workloadPct) {
        this.workloadPct = workloadPct;
    }

    public Long getRecommendedAlternativeProviderId() {
        return recommendedAlternativeProviderId;
    }

    public void setRecommendedAlternativeProviderId(Long recommendedAlternativeProviderId) {
        this.recommendedAlternativeProviderId = recommendedAlternativeProviderId;
    }

    public String getRecommendedAlternativeProviderName() {
        return recommendedAlternativeProviderName;
    }

    public void setRecommendedAlternativeProviderName(String recommendedAlternativeProviderName) {
        this.recommendedAlternativeProviderName = recommendedAlternativeProviderName;
    }

    public String getAlternativeReason() {
        return alternativeReason;
    }

    public void setAlternativeReason(String alternativeReason) {
        this.alternativeReason = alternativeReason;
    }
}
