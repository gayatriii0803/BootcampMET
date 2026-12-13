package com.team9.appointment.dto.appointment;

import com.team9.appointment.entity.enums.VisitMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CreateAppointmentRequest {

    @NotNull(message = "Time slot ID is required")
    private Long timeSlotId;

    @Size(max = 255, message = "Reason cannot exceed 255 characters")
    private String reason;

    private Long serviceOfferingId;

    @Size(max = 40, message = "Promo code cannot exceed 40 characters")
    private String promoCode;

    @Size(max = 2000, message = "Intake notes cannot exceed 2000 characters")
    private String intakeNotes;

    @Size(max = 200)
    private String attachmentName;

    @Size(max = 100)
    private String attachmentContentType;

    @Size(max = 1000000, message = "Uploaded file is too large (max ~700KB)")
    private String attachmentDataUrl;

    private VisitMode visitMode = VisitMode.IN_PERSON;

    private Long dependentProfileId;

    public Long getTimeSlotId() {
        return timeSlotId;
    }

    public void setTimeSlotId(Long timeSlotId) {
        this.timeSlotId = timeSlotId;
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

    public String getAttachmentName() {
        return attachmentName;
    }

    public void setAttachmentName(String attachmentName) {
        this.attachmentName = attachmentName;
    }

    public String getAttachmentContentType() {
        return attachmentContentType;
    }

    public void setAttachmentContentType(String attachmentContentType) {
        this.attachmentContentType = attachmentContentType;
    }

    public String getAttachmentDataUrl() {
        return attachmentDataUrl;
    }

    public void setAttachmentDataUrl(String attachmentDataUrl) {
        this.attachmentDataUrl = attachmentDataUrl;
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
