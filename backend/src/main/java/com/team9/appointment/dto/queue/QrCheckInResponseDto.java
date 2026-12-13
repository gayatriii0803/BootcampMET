package com.team9.appointment.dto.queue;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import java.time.LocalDateTime;

public class QrCheckInResponseDto {

    private String statusMessage;
    private AppointmentResponseDto appointment;
    private QueueEntryDto queueEntry;
    private Integer currentlyServingToken;
    private String currentlyServingTokenCode;
    private LocalDateTime checkedInAt;
    private LocalDateTime lastUpdatedAt;

    public String getStatusMessage() {
        return statusMessage;
    }

    public void setStatusMessage(String statusMessage) {
        this.statusMessage = statusMessage;
    }

    public AppointmentResponseDto getAppointment() {
        return appointment;
    }

    public void setAppointment(AppointmentResponseDto appointment) {
        this.appointment = appointment;
    }

    public QueueEntryDto getQueueEntry() {
        return queueEntry;
    }

    public void setQueueEntry(QueueEntryDto queueEntry) {
        this.queueEntry = queueEntry;
    }

    public Integer getCurrentlyServingToken() {
        return currentlyServingToken;
    }

    public void setCurrentlyServingToken(Integer currentlyServingToken) {
        this.currentlyServingToken = currentlyServingToken;
    }

    public String getCurrentlyServingTokenCode() {
        return currentlyServingTokenCode;
    }

    public void setCurrentlyServingTokenCode(String currentlyServingTokenCode) {
        this.currentlyServingTokenCode = currentlyServingTokenCode;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(LocalDateTime checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public LocalDateTime getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
}
