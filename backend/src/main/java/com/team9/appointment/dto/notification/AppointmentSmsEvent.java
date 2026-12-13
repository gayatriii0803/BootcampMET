package com.team9.appointment.dto.notification;

import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentSmsEvent(
        EventType eventType,
        Long appointmentId,
        String bookingReference,
        String customerName,
        String customerPhone,
        String providerName,
        LocalDate slotDate,
        LocalTime startTime,
        String customerEmail,
        Integer tokenNumber,
        Integer peopleAhead
) {
    public AppointmentSmsEvent(
            EventType eventType,
            Long appointmentId,
            String bookingReference,
            String customerName,
            String customerPhone,
            String providerName,
            LocalDate slotDate,
            LocalTime startTime
    ) {
        this(
                eventType,
                appointmentId,
                bookingReference,
                customerName,
                customerPhone,
                providerName,
                slotDate,
                startTime,
                null,
                null,
                null
        );
    }

    public AppointmentSmsEvent(
            EventType eventType,
            Long appointmentId,
            String bookingReference,
            String customerName,
            String customerPhone,
            String providerName,
            LocalDate slotDate,
            LocalTime startTime,
            String customerEmail,
            Integer tokenNumber
    ) {
        this(
                eventType,
                appointmentId,
                bookingReference,
                customerName,
                customerPhone,
                providerName,
                slotDate,
                startTime,
                customerEmail,
                tokenNumber,
                null
        );
    }

    public enum EventType {
        BOOKING,
        CANCELLATION,
        RESCHEDULE,
        CHECK_IN,
        APPROACHING,
        SERVING,
        COMPLETED,
        REMINDER,
        WAITLIST_OFFER,
        PROVIDER_LEAVE,
        PAYMENT_CONFIRMED
    }
}
