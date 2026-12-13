package com.team9.appointment.dto.admin;

public class AdminStatsDto {

    private long totalUsers;
    private long totalCustomers;
    private long totalProviders;
    private long totalAppointments;
    private long activeQueueCount;
    private long completedAppointments;
    private long cancelledAppointments;
    private long waitingListCount;

    public long getTotalUsers() {
        return totalUsers;
    }

    public void setTotalUsers(long totalUsers) {
        this.totalUsers = totalUsers;
    }

    public long getTotalCustomers() {
        return totalCustomers;
    }

    public void setTotalCustomers(long totalCustomers) {
        this.totalCustomers = totalCustomers;
    }

    public long getTotalProviders() {
        return totalProviders;
    }

    public void setTotalProviders(long totalProviders) {
        this.totalProviders = totalProviders;
    }

    public long getTotalAppointments() {
        return totalAppointments;
    }

    public void setTotalAppointments(long totalAppointments) {
        this.totalAppointments = totalAppointments;
    }

    public long getActiveQueueCount() {
        return activeQueueCount;
    }

    public void setActiveQueueCount(long activeQueueCount) {
        this.activeQueueCount = activeQueueCount;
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

    public long getWaitingListCount() {
        return waitingListCount;
    }

    public void setWaitingListCount(long waitingListCount) {
        this.waitingListCount = waitingListCount;
    }
}
