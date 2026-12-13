package com.team9.appointment.dto.provider;

import com.team9.appointment.dto.slot.TimeSlotResponseDto;
import java.util.List;

public class LeaveAlternativesDto {

    private Long appointmentId;
    private String bookingReference;
    private String currentProviderName;
    private boolean affectedByLeave;
    private String leaveReason;
    private List<ProviderResponseDto> alternativeProviders;
    private List<TimeSlotResponseDto> alternativeSlots;

    public Long getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Long appointmentId) {
        this.appointmentId = appointmentId;
    }

    public String getBookingReference() {
        return bookingReference;
    }

    public void setBookingReference(String bookingReference) {
        this.bookingReference = bookingReference;
    }

    public String getCurrentProviderName() {
        return currentProviderName;
    }

    public void setCurrentProviderName(String currentProviderName) {
        this.currentProviderName = currentProviderName;
    }

    public boolean isAffectedByLeave() {
        return affectedByLeave;
    }

    public void setAffectedByLeave(boolean affectedByLeave) {
        this.affectedByLeave = affectedByLeave;
    }

    public String getLeaveReason() {
        return leaveReason;
    }

    public void setLeaveReason(String leaveReason) {
        this.leaveReason = leaveReason;
    }

    public List<ProviderResponseDto> getAlternativeProviders() {
        return alternativeProviders;
    }

    public void setAlternativeProviders(List<ProviderResponseDto> alternativeProviders) {
        this.alternativeProviders = alternativeProviders;
    }

    public List<TimeSlotResponseDto> getAlternativeSlots() {
        return alternativeSlots;
    }

    public void setAlternativeSlots(List<TimeSlotResponseDto> alternativeSlots) {
        this.alternativeSlots = alternativeSlots;
    }
}
