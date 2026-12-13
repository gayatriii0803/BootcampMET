package com.team9.appointment.dto.provider;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

public class CreateProviderBreakRequest {

    @NotBlank(message = "Break label is required")
    private String label;

    @NotNull(message = "Break start time is required")
    private LocalTime startTime;

    @NotNull(message = "Break end time is required")
    private LocalTime endTime;

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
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
}
