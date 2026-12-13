package com.team9.appointment.dto.intelligence;

import java.time.LocalDate;
import java.util.List;

public class CrowdOverviewDto {

    private LocalDate targetDate;
    private int historicalSampleSize;
    private String forecastDisclaimer;
    private List<DayCrowdForecast> dailyForecast;
    private List<ProviderCrowdInsightDto.HourlyCrowdWindow> hourlyPeakForecast;
    private List<BranchDemandDto> branchDemand;
    private List<WorkloadRecommendation> workloadRecommendations;
    private List<ProviderCrowdInsightDto> providerInsights;

    public static class DayCrowdForecast {
        private LocalDate date;
        private String dayName;
        private String predictedLevel;
        private int predictedBookings;
        private int actualBookedCount;
        private int openCapacity;

        public LocalDate getDate() {
            return date;
        }

        public void setDate(LocalDate date) {
            this.date = date;
        }

        public String getDayName() {
            return dayName;
        }

        public void setDayName(String dayName) {
            this.dayName = dayName;
        }

        public String getPredictedLevel() {
            return predictedLevel;
        }

        public void setPredictedLevel(String predictedLevel) {
            this.predictedLevel = predictedLevel;
        }

        public int getPredictedBookings() {
            return predictedBookings;
        }

        public void setPredictedBookings(int predictedBookings) {
            this.predictedBookings = predictedBookings;
        }

        public int getActualBookedCount() {
            return actualBookedCount;
        }

        public void setActualBookedCount(int actualBookedCount) {
            this.actualBookedCount = actualBookedCount;
        }

        public int getOpenCapacity() {
            return openCapacity;
        }

        public void setOpenCapacity(int openCapacity) {
            this.openCapacity = openCapacity;
        }
    }

    public static class BranchDemandDto {
        private Long branchId;
        private String branchName;
        private String city;
        private int actualAppointmentsToday;
        private int activeQueueNow;
        private String predictedCrowdLevel;
        private int utilizationPct;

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

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public int getActualAppointmentsToday() {
            return actualAppointmentsToday;
        }

        public void setActualAppointmentsToday(int actualAppointmentsToday) {
            this.actualAppointmentsToday = actualAppointmentsToday;
        }

        public int getActiveQueueNow() {
            return activeQueueNow;
        }

        public void setActiveQueueNow(int activeQueueNow) {
            this.activeQueueNow = activeQueueNow;
        }

        public String getPredictedCrowdLevel() {
            return predictedCrowdLevel;
        }

        public void setPredictedCrowdLevel(String predictedCrowdLevel) {
            this.predictedCrowdLevel = predictedCrowdLevel;
        }

        public int getUtilizationPct() {
            return utilizationPct;
        }

        public void setUtilizationPct(int utilizationPct) {
            this.utilizationPct = utilizationPct;
        }
    }

    public static class WorkloadRecommendation {
        private Long overloadedProviderId;
        private String overloadedProviderName;
        private String specialization;
        private String departmentOrCategory;
        private int overloadedQueueCount;
        private int overloadedCapacityPct;
        private Long suggestedProviderId;
        private String suggestedProviderName;
        private int suggestedQueueCount;
        private long suggestedOpenSlots;
        private String recommendationText;

        public Long getOverloadedProviderId() {
            return overloadedProviderId;
        }

        public void setOverloadedProviderId(Long overloadedProviderId) {
            this.overloadedProviderId = overloadedProviderId;
        }

        public String getOverloadedProviderName() {
            return overloadedProviderName;
        }

        public void setOverloadedProviderName(String overloadedProviderName) {
            this.overloadedProviderName = overloadedProviderName;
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

        public int getOverloadedQueueCount() {
            return overloadedQueueCount;
        }

        public void setOverloadedQueueCount(int overloadedQueueCount) {
            this.overloadedQueueCount = overloadedQueueCount;
        }

        public int getOverloadedCapacityPct() {
            return overloadedCapacityPct;
        }

        public void setOverloadedCapacityPct(int overloadedCapacityPct) {
            this.overloadedCapacityPct = overloadedCapacityPct;
        }

        public Long getSuggestedProviderId() {
            return suggestedProviderId;
        }

        public void setSuggestedProviderId(Long suggestedProviderId) {
            this.suggestedProviderId = suggestedProviderId;
        }

        public String getSuggestedProviderName() {
            return suggestedProviderName;
        }

        public void setSuggestedProviderName(String suggestedProviderName) {
            this.suggestedProviderName = suggestedProviderName;
        }

        public int getSuggestedQueueCount() {
            return suggestedQueueCount;
        }

        public void setSuggestedQueueCount(int suggestedQueueCount) {
            this.suggestedQueueCount = suggestedQueueCount;
        }

        public long getSuggestedOpenSlots() {
            return suggestedOpenSlots;
        }

        public void setSuggestedOpenSlots(long suggestedOpenSlots) {
            this.suggestedOpenSlots = suggestedOpenSlots;
        }

        public String getRecommendationText() {
            return recommendationText;
        }

        public void setRecommendationText(String recommendationText) {
            this.recommendationText = recommendationText;
        }
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public void setTargetDate(LocalDate targetDate) {
        this.targetDate = targetDate;
    }

    public int getHistoricalSampleSize() {
        return historicalSampleSize;
    }

    public void setHistoricalSampleSize(int historicalSampleSize) {
        this.historicalSampleSize = historicalSampleSize;
    }

    public String getForecastDisclaimer() {
        return forecastDisclaimer;
    }

    public void setForecastDisclaimer(String forecastDisclaimer) {
        this.forecastDisclaimer = forecastDisclaimer;
    }

    public List<DayCrowdForecast> getDailyForecast() {
        return dailyForecast;
    }

    public void setDailyForecast(List<DayCrowdForecast> dailyForecast) {
        this.dailyForecast = dailyForecast;
    }

    public List<ProviderCrowdInsightDto.HourlyCrowdWindow> getHourlyPeakForecast() {
        return hourlyPeakForecast;
    }

    public void setHourlyPeakForecast(List<ProviderCrowdInsightDto.HourlyCrowdWindow> hourlyPeakForecast) {
        this.hourlyPeakForecast = hourlyPeakForecast;
    }

    public List<BranchDemandDto> getBranchDemand() {
        return branchDemand;
    }

    public void setBranchDemand(List<BranchDemandDto> branchDemand) {
        this.branchDemand = branchDemand;
    }

    public List<WorkloadRecommendation> getWorkloadRecommendations() {
        return workloadRecommendations;
    }

    public void setWorkloadRecommendations(List<WorkloadRecommendation> workloadRecommendations) {
        this.workloadRecommendations = workloadRecommendations;
    }

    public List<ProviderCrowdInsightDto> getProviderInsights() {
        return providerInsights;
    }

    public void setProviderInsights(List<ProviderCrowdInsightDto> providerInsights) {
        this.providerInsights = providerInsights;
    }
}
