package com.team9.appointment.dto.queue;

import jakarta.validation.constraints.NotBlank;

public class QrCheckInRequest {

    @NotBlank(message = "QR payload is required")
    private String qrPayload;

    public String getQrPayload() {
        return qrPayload;
    }

    public void setQrPayload(String qrPayload) {
        this.qrPayload = qrPayload;
    }
}
