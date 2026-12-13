package com.team9.appointment.dto.slot;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

public class GenerateSlotsRequest {

    @NotNull(message = "Slot date is required")
    private LocalDate slotDate;

    @NotNull(message = "Range start time is required")
    private LocalTime rangeStartTime;

    @NotNull(message = "Range end time is required")
    private LocalTime rangeEndTime;

    @NotNull(message = "Slot duration in minutes is required")
    @Min(value = 5, message = "Slot duration must be at least 5 minutes")
    @Max(value = 180, message = "Slot duration cannot exceed 180 minutes")
    private Integer slotDurationMinutes = 30;

    @NotNull(message = "Max capacity is required")
    @Min(value = 1, message = "Capacity must be at least 1")
    @Max(value = 50, message = "Capacity cannot exceed 50")
    private Integer maxCapacity = 1;

    public LocalDate getSlotDate() {
        return slotDate;
    }

    public void setSlotDate(LocalDate slotDate) {
        this.slotDate = slotDate;
    }

    public LocalTime getRangeStartTime() {
        return rangeStartTime;
    }

    public void setRangeStartTime(LocalTime rangeStartTime) {
        this.rangeStartTime = rangeStartTime;
    }

    public LocalTime getRangeEndTime() {
        return rangeEndTime;
    }

    public void setRangeEndTime(LocalTime rangeEndTime) {
        this.rangeEndTime = rangeEndTime;
    }

    public Integer getSlotDurationMinutes() {
        return slotDurationMinutes;
    }

    public void setSlotDurationMinutes(Integer slotDurationMinutes) {
        this.slotDurationMinutes = slotDurationMinutes;
    }

    public Integer getMaxCapacity() {
        return maxCapacity;
    }

    public void setMaxCapacity(Integer maxCapacity) {
        this.maxCapacity = maxCapacity;
    }
}
