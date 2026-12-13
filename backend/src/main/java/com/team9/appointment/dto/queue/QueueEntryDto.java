package com.team9.appointment.dto.queue;

import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.QueuePriority;
import com.team9.appointment.entity.enums.VisitMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class QueueEntryDto {

    private Long appointmentId;
    private String bookingReference;
    private Integer tokenNumber;
    private String tokenCode;
    private String customerName;
    private String customerPhone;
    private LocalDate slotDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private AppointmentStatus status;
    private QueuePriority queuePriority = QueuePriority.NORMAL;
    private String priorityNote;
    private Integer queuePosition;
    private Integer peopleAhead;
    private Integer estimatedWaitMinutes;
    private Integer skippedCount;
    private String reason;
    private LocalDateTime checkedInAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String serviceName;
    private String intakeNotes;
    private boolean hasAttachment;
    private String attachmentName;
    private String attachmentContentType;
    private String attachmentDataUrl;
    private String completionNotes;
    private Integer followUpSuggestedDays;
    private VisitMode visitMode = VisitMode.IN_PERSON;
    private String meetingUrl;
    private Long dependentProfileId;
    private String patientName;
    private String patientRelationship;
    private String qrToken;
    private String qrCodePayload;
    private Long providerId;
    private String providerName;
    private String specialization;
    private String departmentOrCategory;
    private String clinicOrLocation;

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

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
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

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(LocalDateTime checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public String getTokenCode() {
        return tokenCode;
    }

    public void setTokenCode(String tokenCode) {
        this.tokenCode = tokenCode;
    }

    public Integer getSkippedCount() {
        return skippedCount;
    }

    public void setSkippedCount(Integer skippedCount) {
        this.skippedCount = skippedCount;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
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

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public String getIntakeNotes() {
        return intakeNotes;
    }

    public void setIntakeNotes(String intakeNotes) {
        this.intakeNotes = intakeNotes;
    }

    public boolean isHasAttachment() {
        return hasAttachment;
    }

    public void setHasAttachment(boolean hasAttachment) {
        this.hasAttachment = hasAttachment;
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

    public String getCompletionNotes() {
        return completionNotes;
    }

    public void setCompletionNotes(String completionNotes) {
        this.completionNotes = completionNotes;
    }

    public Integer getFollowUpSuggestedDays() {
        return followUpSuggestedDays;
    }

    public void setFollowUpSuggestedDays(Integer followUpSuggestedDays) {
        this.followUpSuggestedDays = followUpSuggestedDays;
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

    public String getQrToken() {
        return qrToken;
    }

    public void setQrToken(String qrToken) {
        this.qrToken = qrToken;
    }

    public String getQrCodePayload() {
        return qrCodePayload;
    }

    public void setQrCodePayload(String qrCodePayload) {
        this.qrCodePayload = qrCodePayload;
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

    public String getDepartmentOrCategory() {
        return departmentOrCategory;
    }

    public void setDepartmentOrCategory(String departmentOrCategory) {
        this.departmentOrCategory = departmentOrCategory;
    }

    public String getClinicOrLocation() {
        return clinicOrLocation;
    }

    public void setClinicOrLocation(String clinicOrLocation) {
        this.clinicOrLocation = clinicOrLocation;
    }
}
