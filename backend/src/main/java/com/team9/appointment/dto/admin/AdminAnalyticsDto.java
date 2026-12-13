package com.team9.appointment.dto.admin;

import java.math.BigDecimal;
import java.util.List;

public class AdminAnalyticsDto {

    private long totalRegisteredUsers;
    private long totalProviders;
    private long totalBranches;
    private BigDecimal totalRevenue = BigDecimal.ZERO;
    private long successfulPaymentsCount;
    private List<BranchPerformanceDto> branchPerformance;
    private long totalAppointments;
    private long dailyBookings;
    private long weeklyBookings;
    private long monthlyBookings;
    private long completedAppointments;
    private long cancelledAppointments;
    private long noShowAppointments;
    private double completionPercentage;
    private double noShowPercentage;
    private double averageWaitingMinutes;
    private List<PeakHourDto> peakBookingHours;
    private List<ProviderPerformanceDto> providerPerformance;
    private List<DailyAnalyticsDto> dailyTrend;

    public static class PeakHourDto {
        private int hour;
        private String hourLabel;
        private long bookingCount;

        public PeakHourDto() {
        }

        public PeakHourDto(int hour, String hourLabel, long bookingCount) {
            this.hour = hour;
            this.hourLabel = hourLabel;
            this.bookingCount = bookingCount;
        }

        public int getHour() {
            return hour;
        }

        public void setHour(int hour) {
            this.hour = hour;
        }

        public String getHourLabel() {
            return hourLabel;
        }

        public void setHourLabel(String hourLabel) {
            this.hourLabel = hourLabel;
        }

        public long getBookingCount() {
            return bookingCount;
        }

        public void setBookingCount(long bookingCount) {
            this.bookingCount = bookingCount;
        }
    }

    public static class ProviderPerformanceDto {
        private Long providerId;
        private String providerName;
        private String specialization;
        private long totalAppointments;
        private long completedAppointments;
        private long cancelledAppointments;
        private long noShowAppointments;
        private double completionRate;
        private double averageRating;
        private int avgServiceMinutes;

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

        public long getTotalAppointments() {
            return totalAppointments;
        }

        public void setTotalAppointments(long totalAppointments) {
            this.totalAppointments = totalAppointments;
        }

        public long getCompletedAppointments() {
            return completedAppointments;
        }

        public void setCompletedAppointments(long completedAppointments) {
            this.completedAppointments = completedAppointments;
        }

        public long getCancelledAppointments() {
            return cancelledAppointments;
        }

        public void setCancelledAppointments(long cancelledAppointments) {
            this.cancelledAppointments = cancelledAppointments;
        }

        public long getNoShowAppointments() {
            return noShowAppointments;
        }

        public void setNoShowAppointments(long noShowAppointments) {
            this.noShowAppointments = noShowAppointments;
        }

        public double getCompletionRate() {
            return completionRate;
        }

        public void setCompletionRate(double completionRate) {
            this.completionRate = completionRate;
        }

        public double getAverageRating() {
            return averageRating;
        }

        public void setAverageRating(double averageRating) {
            this.averageRating = averageRating;
        }

        public int getAvgServiceMinutes() {
            return avgServiceMinutes;
        }

        public void setAvgServiceMinutes(int avgServiceMinutes) {
            this.avgServiceMinutes = avgServiceMinutes;
        }
    }

    public long getTotalRegisteredUsers() {
        return totalRegisteredUsers;
    }

    public void setTotalRegisteredUsers(long totalRegisteredUsers) {
        this.totalRegisteredUsers = totalRegisteredUsers;
    }

    public long getTotalProviders() {
        return totalProviders;
    }

    public void setTotalProviders(long totalProviders) {
        this.totalProviders = totalProviders;
    }

    public long getTotalBranches() {
        return totalBranches;
    }

    public void setTotalBranches(long totalBranches) {
        this.totalBranches = totalBranches;
    }

    public long getTotalAppointments() {
        return totalAppointments;
    }

    public void setTotalAppointments(long totalAppointments) {
        this.totalAppointments = totalAppointments;
    }

    public long getDailyBookings() {
        return dailyBookings;
    }

    public void setDailyBookings(long dailyBookings) {
        this.dailyBookings = dailyBookings;
    }

    public long getWeeklyBookings() {
        return weeklyBookings;
    }

    public void setWeeklyBookings(long weeklyBookings) {
        this.weeklyBookings = weeklyBookings;
    }

    public long getMonthlyBookings() {
        return monthlyBookings;
    }

    public void setMonthlyBookings(long monthlyBookings) {
        this.monthlyBookings = monthlyBookings;
    }

    public long getCompletedAppointments() {
        return completedAppointments;
    }

    public void setCompletedAppointments(long completedAppointments) {
        this.completedAppointments = completedAppointments;
    }

    public long getCancelledAppointments() {
        return cancelledAppointments;
    }

    public void setCancelledAppointments(long cancelledAppointments) {
        this.cancelledAppointments = cancelledAppointments;
    }

    public long getNoShowAppointments() {
        return noShowAppointments;
    }

    public void setNoShowAppointments(long noShowAppointments) {
        this.noShowAppointments = noShowAppointments;
    }

    public double getCompletionPercentage() {
        return completionPercentage;
    }

    public void setCompletionPercentage(double completionPercentage) {
        this.completionPercentage = completionPercentage;
    }

    public double getNoShowPercentage() {
        return noShowPercentage;
    }

    public void setNoShowPercentage(double noShowPercentage) {
        this.noShowPercentage = noShowPercentage;
    }

    public double getAverageWaitingMinutes() {
        return averageWaitingMinutes;
    }

    public void setAverageWaitingMinutes(double averageWaitingMinutes) {
        this.averageWaitingMinutes = averageWaitingMinutes;
    }

    public List<PeakHourDto> getPeakBookingHours() {
        return peakBookingHours;
    }

    public void setPeakBookingHours(List<PeakHourDto> peakBookingHours) {
        this.peakBookingHours = peakBookingHours;
    }

    public List<ProviderPerformanceDto> getProviderPerformance() {
        return providerPerformance;
    }

    public void setProviderPerformance(List<ProviderPerformanceDto> providerPerformance) {
        this.providerPerformance = providerPerformance;
    }

    public List<DailyAnalyticsDto> getDailyTrend() {
        return dailyTrend;
    }

    public void setDailyTrend(List<DailyAnalyticsDto> dailyTrend) {
        this.dailyTrend = dailyTrend;
    }

    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(BigDecimal totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public long getSuccessfulPaymentsCount() {
        return successfulPaymentsCount;
    }

    public void setSuccessfulPaymentsCount(long successfulPaymentsCount) {
        this.successfulPaymentsCount = successfulPaymentsCount;
    }

    public List<BranchPerformanceDto> getBranchPerformance() {
        return branchPerformance;
    }

    public void setBranchPerformance(List<BranchPerformanceDto> branchPerformance) {
        this.branchPerformance = branchPerformance;
    }

    public static class BranchPerformanceDto {
        private Long branchId;
        private String branchName;
        private String city;
        private long providerCount;
        private long totalAppointments;
        private long completedAppointments;
        private BigDecimal revenue = BigDecimal.ZERO;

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

        public long getProviderCount() {
            return providerCount;
        }

        public void setProviderCount(long providerCount) {
            this.providerCount = providerCount;
        }

        public long getTotalAppointments() {
            return totalAppointments;
        }

        public void setTotalAppointments(long totalAppointments) {
            this.totalAppointments = totalAppointments;
        }

        public long getCompletedAppointments() {
            return completedAppointments;
        }

        public void setCompletedAppointments(long completedAppointments) {
            this.completedAppointments = completedAppointments;
        }

        public BigDecimal getRevenue() {
            return revenue;
        }

        public void setRevenue(BigDecimal revenue) {
            this.revenue = revenue;
        }
    }
}
