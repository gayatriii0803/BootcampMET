package com.team9.appointment.dto.admin;

import jakarta.validation.constraints.NotNull;

public class UserRestrictionRequest {

    @NotNull
    private Boolean restricted;

    private String reason;

    public Boolean getRestricted() {
        return restricted;
    }

    public void setRestricted(Boolean restricted) {
        this.restricted = restricted;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
