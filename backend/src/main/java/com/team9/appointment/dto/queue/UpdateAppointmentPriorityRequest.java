package com.team9.appointment.dto.queue;

import com.team9.appointment.entity.enums.QueuePriority;
import jakarta.validation.constraints.NotNull;

public class UpdateAppointmentPriorityRequest {

    @NotNull(message = "Queue priority is required")
    private QueuePriority priority;

    private String note;

    public QueuePriority getPriority() {
        return priority;
    }

    public void setPriority(QueuePriority priority) {
        this.priority = priority;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
