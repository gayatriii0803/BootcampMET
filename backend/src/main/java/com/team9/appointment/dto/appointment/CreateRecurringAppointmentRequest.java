package com.team9.appointment.dto.appointment;

import com.team9.appointment.entity.enums.VisitMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CreateRecurringAppointmentRequest {

    @NotNull(message = "Base time slot ID is required")
    private Long timeSlotId;

    @NotBlank(message = "Recurrence pattern is required (WEEKLY, BIWEEKLY, MONTHLY)")
    private String recurrenceType = "WEEKLY";

    @NotNull(message = "Occurrences count is required")
    @Min(value = 2, message = "Select at least 2 sessions for a recurring series")
    @Max(value = 8, message = "Maximum 8 recurring sessions per series")
    private Integer occurrences = 3;

    @Size(max = 255)
    private String reason;

    private Long serviceOfferingId;

    @Size(max = 40)
    private String promoCode;

    @Size(max = 2000)
    private String intakeNotes;

    private VisitMode visitMode = VisitMode.IN_PERSON;

    private Long dependentProfileId;

    public Long getTimeSlotId() {
        return timeSlotId;
    }

    public void setTimeSlotId(Long timeSlotId) {
        this.timeSlotId = timeSlotId;
    }

    public String getRecurrenceType() {
        return recurrenceType;
    }

    public void setRecurrenceType(String recurrenceType) {
        this.recurrenceType = recurrenceType;
    }

    public Integer getOccurrences() {
        return occurrences;
    }

    public void setOccurrences(Integer occurrences) {
        this.occurrences = occurrences;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getServiceOfferingId() {
        return serviceOfferingId;
    }

    public void setServiceOfferingId(Long serviceOfferingId) {
        this.serviceOfferingId = serviceOfferingId;
    }

    public String getPromoCode() {
        return promoCode;
    }

    public void setPromoCode(String promoCode) {
        this.promoCode = promoCode;
    }

    public String getIntakeNotes() {
        return intakeNotes;
    }

    public void setIntakeNotes(String intakeNotes) {
        this.intakeNotes = intakeNotes;
    }

    public VisitMode getVisitMode() {
        return visitMode != null ? visitMode : VisitMode.IN_PERSON;
    }

    public void setVisitMode(VisitMode visitMode) {
        this.visitMode = visitMode != null ? visitMode : VisitMode.IN_PERSON;
    }

    public Long getDependentProfileId() {
        return dependentProfileId;
    }

    public void setDependentProfileId(Long dependentProfileId) {
        this.dependentProfileId = dependentProfileId;
    }
}
