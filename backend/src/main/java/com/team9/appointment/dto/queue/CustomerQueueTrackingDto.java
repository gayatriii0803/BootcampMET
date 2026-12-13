package com.team9.appointment.dto.queue;

import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.QueuePriority;
import com.team9.appointment.entity.enums.VisitMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class CustomerQueueTrackingDto {

    private Long appointmentId;
    private String bookingReference;
    private Integer tokenNumber;
    private String tokenCode;
    private Long providerId;
    private String providerName;
    private String specialization;
    private String clinicOrLocation;
    private LocalDate slotDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private AppointmentStatus status;
    private QueuePriority queuePriority = QueuePriority.NORMAL;
    private String priorityNote;
    private Integer queuePosition;
    private Integer peopleAhead;
    private Integer estimatedWaitMinutes;
    private Integer avgServiceMinutes;
    private Integer effectiveServiceMinutes;
    private Boolean providerAvailable;
    private Boolean queuePaused;
    private String queuePauseMessage;
    private Integer currentlyServingToken;
    private String currentlyServingTokenCode;
    private int totalInQueue;
    private LocalDateTime lastUpdatedAt;
    private String estimatedWaitNote;
    private Integer estimatedWaitMinMinutes;
    private Integer estimatedWaitMaxMinutes;
    private LocalTime predictedStartTime;
    private LocalTime predictedWindowEndTime;
    private String predictionWindowText;
    private String predictionConfidence;
    private Integer historicalSampleCount;
    private Integer delayAdjustedMinutes;
    private Double noShowAdjustedFactor;
    private VisitMode visitMode = VisitMode.IN_PERSON;
    private String meetingUrl;
    private Long dependentProfileId;
    private String patientName;
    private String patientRelationship;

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

    public Integer getTokenNumber() {
        return tokenNumber;
    }

    public void setTokenNumber(Integer tokenNumber) {
        this.tokenNumber = tokenNumber;
    }

    public Long getProviderId() {
        return providerId;
    }

    public void setProviderId(Long providerId) {
        this.providerId = providerId;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public String getClinicOrLocation() {
        return clinicOrLocation;
    }

    public void setClinicOrLocation(String clinicOrLocation) {
        this.clinicOrLocation = clinicOrLocation;
    }

    public LocalDate getSlotDate() {
        return slotDate;
    }

    public void setSlotDate(LocalDate slotDate) {
        this.slotDate = slotDate;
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

    public AppointmentStatus getStatus() {
        return status;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    public Integer getQueuePosition() {
        return queuePosition;
    }

    public void setQueuePosition(Integer queuePosition) {
        this.queuePosition = queuePosition;
    }

    public Integer getPeopleAhead() {
        return peopleAhead;
    }

    public void setPeopleAhead(Integer peopleAhead) {
        this.peopleAhead = peopleAhead;
    }

    public Integer getEstimatedWaitMinutes() {
        return estimatedWaitMinutes;
    }

    public void setEstimatedWaitMinutes(Integer estimatedWaitMinutes) {
        this.estimatedWaitMinutes = estimatedWaitMinutes;
    }

    public Integer getAvgServiceMinutes() {
        return avgServiceMinutes;
    }

    public void setAvgServiceMinutes(Integer avgServiceMinutes) {
        this.avgServiceMinutes = avgServiceMinutes;
    }

    public Integer getCurrentlyServingToken() {
        return currentlyServingToken;
    }

    public void setCurrentlyServingToken(Integer currentlyServingToken) {
        this.currentlyServingToken = currentlyServingToken;
    }

    public int getTotalInQueue() {
        return totalInQueue;
    }

    public void setTotalInQueue(int totalInQueue) {
        this.totalInQueue = totalInQueue;
    }

    public String getTokenCode() {
        return tokenCode;
    }

    public void setTokenCode(String tokenCode) {
        this.tokenCode = tokenCode;
    }

    public Integer getEffectiveServiceMinutes() {
        return effectiveServiceMinutes;
    }

    public void setEffectiveServiceMinutes(Integer effectiveServiceMinutes) {
        this.effectiveServiceMinutes = effectiveServiceMinutes;
    }

    public Boolean getProviderAvailable() {
        return providerAvailable;
    }

    public void setProviderAvailable(Boolean providerAvailable) {
        this.providerAvailable = providerAvailable;
    }

    public String getCurrentlyServingTokenCode() {
        return currentlyServingTokenCode;
    }

    public void setCurrentlyServingTokenCode(String currentlyServingTokenCode) {
        this.currentlyServingTokenCode = currentlyServingTokenCode;
    }

    public LocalDateTime getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }

    public String getEstimatedWaitNote() {
        return estimatedWaitNote;
    }

    public void setEstimatedWaitNote(String estimatedWaitNote) {
        this.estimatedWaitNote = estimatedWaitNote;
    }

    public QueuePriority getQueuePriority() {
        return queuePriority;
    }

    public void setQueuePriority(QueuePriority queuePriority) {
        this.queuePriority = queuePriority;
    }

    public String getPriorityNote() {
        return priorityNote;
    }

    public void setPriorityNote(String priorityNote) {
        this.priorityNote = priorityNote;
    }

    public Integer getEstimatedWaitMinMinutes() {
        return estimatedWaitMinMinutes;
    }

    public void setEstimatedWaitMinMinutes(Integer estimatedWaitMinMinutes) {
        this.estimatedWaitMinMinutes = estimatedWaitMinMinutes;
    }

    public Integer getEstimatedWaitMaxMinutes() {
        return estimatedWaitMaxMinutes;
    }

    public void setEstimatedWaitMaxMinutes(Integer estimatedWaitMaxMinutes) {
        this.estimatedWaitMaxMinutes = estimatedWaitMaxMinutes;
    }

    public LocalTime getPredictedStartTime() {
        return predictedStartTime;
    }

    public void setPredictedStartTime(LocalTime predictedStartTime) {
        this.predictedStartTime = predictedStartTime;
    }

    public LocalTime getPredictedWindowEndTime() {
        return predictedWindowEndTime;
    }

    public void setPredictedWindowEndTime(LocalTime predictedWindowEndTime) {
        this.predictedWindowEndTime = predictedWindowEndTime;
    }

    public String getPredictionWindowText() {
        return predictionWindowText;
    }

    public void setPredictionWindowText(String predictionWindowText) {
        this.predictionWindowText = predictionWindowText;
    }

    public String getPredictionConfidence() {
        return predictionConfidence;
    }

    public void setPredictionConfidence(String predictionConfidence) {
        this.predictionConfidence = predictionConfidence;
    }

    public Integer getHistoricalSampleCount() {
        return historicalSampleCount;
    }

    public void setHistoricalSampleCount(Integer historicalSampleCount) {
        this.historicalSampleCount = historicalSampleCount;
    }

    public Integer getDelayAdjustedMinutes() {
        return delayAdjustedMinutes;
    }

    public void setDelayAdjustedMinutes(Integer delayAdjustedMinutes) {
        this.delayAdjustedMinutes = delayAdjustedMinutes;
    }

    public Double getNoShowAdjustedFactor() {
        return noShowAdjustedFactor;
    }

    public void setNoShowAdjustedFactor(Double noShowAdjustedFactor) {
        this.noShowAdjustedFactor = noShowAdjustedFactor;
    }

    public Boolean getQueuePaused() {
        return queuePaused;
    }

    public void setQueuePaused(Boolean queuePaused) {
        this.queuePaused = queuePaused;
    }

    public String getQueuePauseMessage() {
        return queuePauseMessage;
    }

    public void setQueuePauseMessage(String queuePauseMessage) {
        this.queuePauseMessage = queuePauseMessage;
    }

    public VisitMode getVisitMode() {
        return visitMode != null ? visitMode : VisitMode.IN_PERSON;
    }

    public void setVisitMode(VisitMode visitMode) {
        this.visitMode = visitMode != null ? visitMode : VisitMode.IN_PERSON;
    }

    public String getMeetingUrl() {
        return meetingUrl;
    }

    public void setMeetingUrl(String meetingUrl) {
        this.meetingUrl = meetingUrl;
    }

    public Long getDependentProfileId() {
        return dependentProfileId;
    }

    public void setDependentProfileId(Long dependentProfileId) {
        this.dependentProfileId = dependentProfileId;
    }

    public String getPatientName() {
        return patientName;
    }

    public void setPatientName(String patientName) {
        this.patientName = patientName;
    }

    public String getPatientRelationship() {
        return patientRelationship;
    }

    public void setPatientRelationship(String patientRelationship) {
        this.patientRelationship = patientRelationship;
    }
}
