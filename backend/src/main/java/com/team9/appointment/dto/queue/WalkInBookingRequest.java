package com.team9.appointment.dto.queue;

import com.team9.appointment.entity.enums.VisitMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class WalkInBookingRequest {

    @NotNull(message = "Time slot ID is required")
    private Long timeSlotId;

    @NotBlank(message = "Visitor name is required")
    @Size(min = 2, max = 120, message = "Visitor name must be 2 to 120 characters")
    private String customerName;

    @Size(max = 20, message = "Phone number cannot exceed 20 characters")
    private String customerPhone;

    private String customerEmail;

    @Size(max = 255, message = "Reason cannot exceed 255 characters")
    private String reason;

    private VisitMode visitMode = VisitMode.IN_PERSON;

    public Long getTimeSlotId() {
        return timeSlotId;
    }

    public void setTimeSlotId(Long timeSlotId) {
        this.timeSlotId = timeSlotId;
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

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public VisitMode getVisitMode() {
        return visitMode != null ? visitMode : VisitMode.IN_PERSON;
    }

    public void setVisitMode(VisitMode visitMode) {
        this.visitMode = visitMode != null ? visitMode : VisitMode.IN_PERSON;
    }
}
