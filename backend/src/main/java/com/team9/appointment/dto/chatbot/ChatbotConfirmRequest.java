package com.team9.appointment.dto.chatbot;

import jakarta.validation.constraints.NotBlank;

public class ChatbotConfirmRequest {

    @NotBlank(message = "Action type is required")
    private String actionType;

    private Long slotId;
    private Long appointmentId;
    private Long newTimeSlotId;
    private String reason;

    public String getActionType() {
        return actionType;
    }

    public void setActionType(String actionType) {
        this.actionType = actionType;
    }

    public Long getSlotId() {
        return slotId;
    }

    public void setSlotId(Long slotId) {
        this.slotId = slotId;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Long appointmentId) {
        this.appointmentId = appointmentId;
    }

    public Long getNewTimeSlotId() {
        return newTimeSlotId;
    }

    public void setNewTimeSlotId(Long newTimeSlotId) {
        this.newTimeSlotId = newTimeSlotId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
