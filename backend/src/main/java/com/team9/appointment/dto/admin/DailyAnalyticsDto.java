package com.team9.appointment.dto.admin;

import java.time.LocalDate;

public class DailyAnalyticsDto {

    private LocalDate date;
    private long totalBookings;
    private long completedCount;
    private long cancelledCount;

    public DailyAnalyticsDto() {
    }

    public DailyAnalyticsDto(LocalDate date, long totalBookings, long completedCount, long cancelledCount) {
        this.date = date;
        this.totalBookings = totalBookings;
        this.completedCount = completedCount;
        this.cancelledCount = cancelledCount;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public long getTotalBookings() {
        return totalBookings;
    }

    public void setTotalBookings(long totalBookings) {
        this.totalBookings = totalBookings;
    }

    public long getCompletedCount() {
        return completedCount;
    }

    public void setCompletedCount(long completedCount) {
        this.completedCount = completedCount;
    }

    public long getCancelledCount() {
        return cancelledCount;
    }

    public void setCancelledCount(long cancelledCount) {
        this.cancelledCount = cancelledCount;
    }
}
