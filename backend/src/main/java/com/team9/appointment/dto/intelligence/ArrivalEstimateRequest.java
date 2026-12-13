package com.team9.appointment.dto.intelligence;

import jakarta.validation.constraints.NotNull;

public class ArrivalEstimateRequest {

    @NotNull(message = "Appointment ID is required")
    private Long appointmentId;

    // Supplied voluntarily by browser geolocation when the user requests travel ETA (not persisted in DB)
    private Double originLat;
    private Double originLng;

    // Optional manual travel duration fallback in minutes
    private Integer manualTravelMinutes;

    public Long getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Long appointmentId) {
        this.appointmentId = appointmentId;
    }

    public Double getOriginLat() {
        return originLat;
    }

    public void setOriginLat(Double originLat) {
        this.originLat = originLat;
    }

    public Double getOriginLng() {
        return originLng;
    }

    public void setOriginLng(Double originLng) {
        this.originLng = originLng;
    }

    public Integer getManualTravelMinutes() {
        return manualTravelMinutes;
    }

    public void setManualTravelMinutes(Integer manualTravelMinutes) {
        this.manualTravelMinutes = manualTravelMinutes;
    }
}
