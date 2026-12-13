package com.team9.appointment.dto.queue;

import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.QueuePriority;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public class PublicQueueBoardDto {

    private Long providerId;
    private String providerName;
    private String specialization;
    private String clinicOrLocation;
    private LocalDate date;
    private Integer avgServiceMinutes;
    private Integer effectiveServiceMinutes;
    private Boolean providerAvailable;
    private Boolean queuePaused;
    private String queuePauseMessage;
    private Integer currentlyServingToken;
    private String currentlyServingTokenCode;
    private int waitingCount;
    private LocalDateTime lastUpdatedAt;
    private List<PublicQueueItem> entries;

    public static class PublicQueueItem {
        private Integer tokenNumber;
        private String tokenCode;
        private String bookingReference;
        private String displayName;
        private LocalTime startTime;
        private AppointmentStatus status;
        private QueuePriority queuePriority = QueuePriority.NORMAL;
        private Integer queuePosition;
        private Integer estimatedWaitMinutes;

        public Integer getTokenNumber() {
            return tokenNumber;
        }

        public void setTokenNumber(Integer tokenNumber) {
            this.tokenNumber = tokenNumber;
        }

        public String getTokenCode() {
            return tokenCode;
        }

        public void setTokenCode(String tokenCode) {
            this.tokenCode = tokenCode;
        }

        public String getBookingReference() {
            return bookingReference;
        }

        public void setBookingReference(String bookingReference) {
            this.bookingReference = bookingReference;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        public LocalTime getStartTime() {
            return startTime;
        }

        public void setStartTime(LocalTime startTime) {
            this.startTime = startTime;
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

        public Integer getEstimatedWaitMinutes() {
            return estimatedWaitMinutes;
        }

        public void setEstimatedWaitMinutes(Integer estimatedWaitMinutes) {
            this.estimatedWaitMinutes = estimatedWaitMinutes;
        }

        public QueuePriority getQueuePriority() {
            return queuePriority;
        }

        public void setQueuePriority(QueuePriority queuePriority) {
            this.queuePriority = queuePriority;
        }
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

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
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

    public int getWaitingCount() {
        return waitingCount;
    }

    public void setWaitingCount(int waitingCount) {
        this.waitingCount = waitingCount;
    }

    public List<PublicQueueItem> getEntries() {
        return entries;
    }

    public void setEntries(List<PublicQueueItem> entries) {
        this.entries = entries;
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
}
