package com.team9.appointment.dto.appointment;

import jakarta.validation.constraints.NotNull;

public class RescheduleAppointmentRequest {

    @NotNull(message = "New time slot ID is required")
    private Long newTimeSlotId;

    public Long getNewTimeSlotId() {
        return newTimeSlotId;
    }

    public void setNewTimeSlotId(Long newTimeSlotId) {
        this.newTimeSlotId = newTimeSlotId;
    }
}
