package com.team9.appointment.dto.queue;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class TransferQueueRequest {

    @NotNull(message = "Target provider ID is required")
    private Long targetProviderId;

    private Long targetTimeSlotId;

    @Size(max = 255, message = "Transfer reason cannot exceed 255 characters")
    private String reason;

    public Long getTargetProviderId() {
        return targetProviderId;
    }

    public void setTargetProviderId(Long targetProviderId) {
        this.targetProviderId = targetProviderId;
    }

    public Long getTargetTimeSlotId() {
        return targetTimeSlotId;
    }

    public void setTargetTimeSlotId(Long targetTimeSlotId) {
        this.targetTimeSlotId = targetTimeSlotId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
