package com.team9.appointment.dto.waitlist;

import com.team9.appointment.entity.enums.WaitingListStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class WaitlistResponseDto {

    private Long id;
    private Long customerId;
    private String customerName;
    private String customerEmail;
    private Long providerId;
    private String providerName;
    private String specialization;
    private Long timeSlotId;
    private LocalTime slotStartTime;
    private LocalTime slotEndTime;
    private Long offeredSlotId;
    private LocalTime offeredStartTime;
    private LocalTime offeredEndTime;
    private LocalDate desiredDate;
    private WaitingListStatus status;
    private Integer queuePosition;
    private LocalDateTime notifiedAt;
    private LocalDateTime offerExpiresAt;
    private Long offerRemainingSeconds;
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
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

    public Long getTimeSlotId() {
        return timeSlotId;
    }

    public void setTimeSlotId(Long timeSlotId) {
        this.timeSlotId = timeSlotId;
    }

    public LocalTime getSlotStartTime() {
        return slotStartTime;
    }

    public void setSlotStartTime(LocalTime slotStartTime) {
        this.slotStartTime = slotStartTime;
    }

    public LocalTime getSlotEndTime() {
        return slotEndTime;
    }

    public void setSlotEndTime(LocalTime slotEndTime) {
        this.slotEndTime = slotEndTime;
    }

    public Long getOfferedSlotId() {
        return offeredSlotId;
    }

    public void setOfferedSlotId(Long offeredSlotId) {
        this.offeredSlotId = offeredSlotId;
    }

    public LocalTime getOfferedStartTime() {
        return offeredStartTime;
    }

    public void setOfferedStartTime(LocalTime offeredStartTime) {
        this.offeredStartTime = offeredStartTime;
    }

    public LocalTime getOfferedEndTime() {
        return offeredEndTime;
    }

    public void setOfferedEndTime(LocalTime offeredEndTime) {
        this.offeredEndTime = offeredEndTime;
    }

    public LocalDate getDesiredDate() {
        return desiredDate;
    }

    public void setDesiredDate(LocalDate desiredDate) {
        this.desiredDate = desiredDate;
    }

    public WaitingListStatus getStatus() {
        return status;
    }

    public void setStatus(WaitingListStatus status) {
        this.status = status;
    }

    public Integer getQueuePosition() {
        return queuePosition;
    }

    public void setQueuePosition(Integer queuePosition) {
        this.queuePosition = queuePosition;
    }

    public LocalDateTime getNotifiedAt() {
        return notifiedAt;
    }

    public void setNotifiedAt(LocalDateTime notifiedAt) {
        this.notifiedAt = notifiedAt;
    }

    public LocalDateTime getOfferExpiresAt() {
        return offerExpiresAt;
    }

    public void setOfferExpiresAt(LocalDateTime offerExpiresAt) {
        this.offerExpiresAt = offerExpiresAt;
    }

    public Long getOfferRemainingSeconds() {
        return offerRemainingSeconds;
    }

    public void setOfferRemainingSeconds(Long offerRemainingSeconds) {
        this.offerRemainingSeconds = offerRemainingSeconds;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
