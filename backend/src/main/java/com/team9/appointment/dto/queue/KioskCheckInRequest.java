package com.team9.appointment.dto.queue;

import jakarta.validation.constraints.Size;

public class KioskCheckInRequest {

    @Size(max = 120)
    private String qrPayload;

    @Size(max = 40)
    private String bookingReference;

    @Size(max = 20)
    private String phone;

    public String getQrPayload() {
        return qrPayload;
    }

    public void setQrPayload(String qrPayload) {
        this.qrPayload = qrPayload;
    }

    public String getBookingReference() {
        return bookingReference;
    }

    public void setBookingReference(String bookingReference) {
        this.bookingReference = bookingReference;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
