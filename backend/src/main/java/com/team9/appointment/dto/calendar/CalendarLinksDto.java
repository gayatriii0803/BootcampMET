package com.team9.appointment.dto.calendar;

public class CalendarLinksDto {

    private Long appointmentId;
    private String bookingReference;
    private String googleCalendarUrl;
    private String outlookWebUrl;
    private String office365Url;
    private String icsDownloadUrl;
    private boolean oauthConfigured;
    private String syncNote;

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

    public String getGoogleCalendarUrl() {
        return googleCalendarUrl;
    }

    public void setGoogleCalendarUrl(String googleCalendarUrl) {
        this.googleCalendarUrl = googleCalendarUrl;
    }

    public String getOutlookWebUrl() {
        return outlookWebUrl;
    }

    public void setOutlookWebUrl(String outlookWebUrl) {
        this.outlookWebUrl = outlookWebUrl;
    }

    public String getOffice365Url() {
        return office365Url;
    }

    public void setOffice365Url(String office365Url) {
        this.office365Url = office365Url;
    }

    public String getIcsDownloadUrl() {
        return icsDownloadUrl;
    }

    public void setIcsDownloadUrl(String icsDownloadUrl) {
        this.icsDownloadUrl = icsDownloadUrl;
    }

    public boolean isOauthConfigured() {
        return oauthConfigured;
    }

    public void setOauthConfigured(boolean oauthConfigured) {
        this.oauthConfigured = oauthConfigured;
    }

    public String getSyncNote() {
        return syncNote;
    }

    public void setSyncNote(String syncNote) {
        this.syncNote = syncNote;
    }
}
