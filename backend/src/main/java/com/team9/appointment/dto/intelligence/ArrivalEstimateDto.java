package com.team9.appointment.dto.intelligence;

import java.time.LocalDate;
import java.time.LocalTime;

public class ArrivalEstimateDto {

    private Long appointmentId;
    private String bookingReference;
    private String destinationLabel;
    private LocalDate appointmentDate;
    private LocalTime appointmentTime;
    private int estimatedTravelMinutes;
    private Double distanceKm;
    private String estimationMethod; // HAVERSINE_GPS | MANUAL_INPUT | DEFAULT_URBAN_ESTIMATE
    private LocalTime recommendedDepartureTime;
    private String arrivalAdvice;
    private String directionsUrl;
    private boolean shouldLeaveNow;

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

    public String getDestinationLabel() {
        return destinationLabel;
    }

    public void setDestinationLabel(String destinationLabel) {
        this.destinationLabel = destinationLabel;
    }

    public LocalDate getAppointmentDate() {
        return appointmentDate;
    }

    public void setAppointmentDate(LocalDate appointmentDate) {
        this.appointmentDate = appointmentDate;
    }

    public LocalTime getAppointmentTime() {
        return appointmentTime;
    }

    public void setAppointmentTime(LocalTime appointmentTime) {
        this.appointmentTime = appointmentTime;
    }

    public int getEstimatedTravelMinutes() {
        return estimatedTravelMinutes;
    }

    public void setEstimatedTravelMinutes(int estimatedTravelMinutes) {
        this.estimatedTravelMinutes = estimatedTravelMinutes;
    }

    public Double getDistanceKm() {
        return distanceKm;
    }

    public void setDistanceKm(Double distanceKm) {
        this.distanceKm = distanceKm;
    }

    public String getEstimationMethod() {
        return estimationMethod;
    }

    public void setEstimationMethod(String estimationMethod) {
        this.estimationMethod = estimationMethod;
    }

    public LocalTime getRecommendedDepartureTime() {
        return recommendedDepartureTime;
    }

    public void setRecommendedDepartureTime(LocalTime recommendedDepartureTime) {
        this.recommendedDepartureTime = recommendedDepartureTime;
    }

    public String getArrivalAdvice() {
        return arrivalAdvice;
    }

    public void setArrivalAdvice(String arrivalAdvice) {
        this.arrivalAdvice = arrivalAdvice;
    }

    public String getDirectionsUrl() {
        return directionsUrl;
    }

    public void setDirectionsUrl(String directionsUrl) {
        this.directionsUrl = directionsUrl;
    }

    public boolean isShouldLeaveNow() {
        return shouldLeaveNow;
    }

    public void setShouldLeaveNow(boolean shouldLeaveNow) {
        this.shouldLeaveNow = shouldLeaveNow;
    }
}
