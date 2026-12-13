package com.team9.appointment.dto.queue;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class QueuePauseRequest {

    @NotNull(message = "Paused flag is required")
    private Boolean paused;

    @Size(max = 255, message = "Pause message cannot exceed 255 characters")
    private String message;

    public Boolean getPaused() {
        return paused;
    }

    public void setPaused(Boolean paused) {
        this.paused = paused;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
