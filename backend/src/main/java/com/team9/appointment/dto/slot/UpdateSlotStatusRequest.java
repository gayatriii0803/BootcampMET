package com.team9.appointment.dto.slot;

import com.team9.appointment.entity.enums.SlotStatus;
import jakarta.validation.constraints.NotNull;

public class UpdateSlotStatusRequest {

    @NotNull(message = "Status is required")
    private SlotStatus status;

    public SlotStatus getStatus() {
        return status;
    }

    public void setStatus(SlotStatus status) {
        this.status = status;
    }
}
