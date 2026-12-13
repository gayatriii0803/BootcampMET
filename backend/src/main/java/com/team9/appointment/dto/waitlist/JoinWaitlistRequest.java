package com.team9.appointment.dto.waitlist;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class JoinWaitlistRequest {

    @NotNull(message = "Provider ID is required")
    private Long providerId;

    private Long timeSlotId;

    @NotNull(message = "Desired date is required")
    private LocalDate desiredDate;

    public Long getProviderId() {
        return providerId;
    }

    public void setProviderId(Long providerId) {
        this.providerId = providerId;
    }

    public Long getTimeSlotId() {
        return timeSlotId;
    }

    public void setTimeSlotId(Long timeSlotId) {
        this.timeSlotId = timeSlotId;
    }

    public LocalDate getDesiredDate() {
        return desiredDate;
    }

    public void setDesiredDate(LocalDate desiredDate) {
        this.desiredDate = desiredDate;
    }
}
