package com.team9.appointment.dto.appointment;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class RecurringBookingResultDto {

    private int requestedCount;
    private int bookedCount;
    private List<AppointmentResponseDto> bookedAppointments = new ArrayList<>();
    private List<LocalDate> skippedDates = new ArrayList<>();
    private String message;

    public int getRequestedCount() {
        return requestedCount;
    }

    public void setRequestedCount(int requestedCount) {
        this.requestedCount = requestedCount;
    }

    public int getBookedCount() {
        return bookedCount;
    }

    public void setBookedCount(int bookedCount) {
        this.bookedCount = bookedCount;
    }

    public List<AppointmentResponseDto> getBookedAppointments() {
        return bookedAppointments;
    }

    public void setBookedAppointments(List<AppointmentResponseDto> bookedAppointments) {
        this.bookedAppointments = bookedAppointments;
    }

    public List<LocalDate> getSkippedDates() {
        return skippedDates;
    }

    public void setSkippedDates(List<LocalDate> skippedDates) {
        this.skippedDates = skippedDates;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
