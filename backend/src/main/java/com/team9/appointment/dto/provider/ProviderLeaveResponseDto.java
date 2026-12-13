package com.team9.appointment.dto.provider;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.entity.enums.LeaveType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public class ProviderLeaveResponseDto {

    private Long id;
    private Long providerId;
    private LeaveType leaveType;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String reason;
    private Boolean active;
    private LocalDateTime createdAt;
    private int affectedAppointmentsCount;
    private List<AppointmentResponseDto> affectedAppointments;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProviderId() {
        return providerId;
    }

    public void setProviderId(Long providerId) {
        this.providerId = providerId;
    }

    public LeaveType getLeaveType() {
        return leaveType;
    }

    public void setLeaveType(LeaveType leaveType) {
        this.leaveType = leaveType;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public int getAffectedAppointmentsCount() {
        return affectedAppointmentsCount;
    }

    public void setAffectedAppointmentsCount(int affectedAppointmentsCount) {
        this.affectedAppointmentsCount = affectedAppointmentsCount;
    }

    public List<AppointmentResponseDto> getAffectedAppointments() {
        return affectedAppointments;
    }

    public void setAffectedAppointments(List<AppointmentResponseDto> affectedAppointments) {
        this.affectedAppointments = affectedAppointments;
    }
}
