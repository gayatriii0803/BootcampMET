package com.team9.appointment.service;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.calendar.CalendarLinksDto;
import com.team9.appointment.entity.enums.AppointmentStatus;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CalendarSyncService {

    private static final DateTimeFormatter ICS_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final ZoneId LOCAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final ZoneId UTC = ZoneId.of("UTC");

    private final String googleClientId;

    public CalendarSyncService(
            @Value("${app.calendar.google.client-id:}") String googleClientId
    ) {
        this.googleClientId = googleClientId != null ? googleClientId.trim() : "";
    }

    public CalendarLinksDto buildCalendarLinks(AppointmentResponseDto appt) {
        ZonedDateTime startUtc = ZonedDateTime.of(appt.getSlotDate(), appt.getStartTime(), LOCAL_ZONE).withZoneSameInstant(UTC);
        ZonedDateTime endUtc = ZonedDateTime.of(appt.getSlotDate(), appt.getEndTime(), LOCAL_ZONE).withZoneSameInstant(UTC);

        String title = "Appointment: " + appt.getProviderName() + " (" + appt.getBookingReference() + ")";
        String branchPart = appt.getBranchName() != null
                ? appt.getBranchName() + (appt.getBranchAddress() != null ? " - " + appt.getBranchAddress() : "")
                : (appt.getClinicOrLocation() != null ? appt.getClinicOrLocation() : "QueueFlow Service Center");
        String details = "Reference: " + appt.getBookingReference()
                + "\nToken: " + (appt.getTokenCode() != null ? appt.getTokenCode() : "#" + appt.getTokenNumber())
                + "\nProvider: " + appt.getProviderName() + " (" + appt.getSpecialization() + ")"
                + "\nBranch/Location: " + branchPart;

        String googleUrl = "https://calendar.google.com/calendar/render?action=TEMPLATE"
                + "&text=" + enc(title)
                + "&dates=" + startUtc.format(ICS_FORMAT) + "/" + endUtc.format(ICS_FORMAT)
                + "&details=" + enc(details)
                + "&location=" + enc(branchPart);

        String isoStart = startUtc.format(DateTimeFormatter.ISO_INSTANT);
        String isoEnd = endUtc.format(DateTimeFormatter.ISO_INSTANT);

        String outlookLive = "https://outlook.live.com/calendar/0/deeplink/compose?path=/calendar/action/compose&rru=addevent"
                + "&subject=" + enc(title)
                + "&startdt=" + enc(isoStart)
                + "&enddt=" + enc(isoEnd)
                + "&body=" + enc(details)
                + "&location=" + enc(branchPart);

        String office365 = "https://outlook.office.com/calendar/0/deeplink/compose?path=/calendar/action/compose&rru=addevent"
                + "&subject=" + enc(title)
                + "&startdt=" + enc(isoStart)
                + "&enddt=" + enc(isoEnd)
                + "&body=" + enc(details)
                + "&location=" + enc(branchPart);

        CalendarLinksDto dto = new CalendarLinksDto();
        dto.setAppointmentId(appt.getId());
        dto.setBookingReference(appt.getBookingReference());
        dto.setGoogleCalendarUrl(googleUrl);
        dto.setOutlookWebUrl(outlookLive);
        dto.setOffice365Url(office365);
        dto.setIcsDownloadUrl("/api/calendar/appointments/" + appt.getId() + "/ics");
        dto.setOauthConfigured(!googleClientId.isEmpty());
        dto.setSyncNote(
                !googleClientId.isEmpty()
                        ? "External Calendar quick-links and OAuth configuration active."
                        : "Google Calendar, Outlook Web, and ICS file export are ready. Set GOOGLE_CALENDAR_CLIENT_ID and GOOGLE_CALENDAR_CLIENT_SECRET for background OAuth sync."
        );
        return dto;
    }

    public String buildIcsContent(AppointmentResponseDto appt) {
        ZonedDateTime startUtc = ZonedDateTime.of(appt.getSlotDate(), appt.getStartTime(), LOCAL_ZONE).withZoneSameInstant(UTC);
        ZonedDateTime endUtc = ZonedDateTime.of(appt.getSlotDate(), appt.getEndTime(), LOCAL_ZONE).withZoneSameInstant(UTC);
        ZonedDateTime nowUtc = ZonedDateTime.now(UTC);

        boolean cancelled = appt.getStatus() == AppointmentStatus.CANCELLED;
        String method = cancelled ? "CANCEL" : "PUBLISH";
        String status = cancelled ? "CANCELLED" : "CONFIRMED";
        String location = appt.getBranchName() != null
                ? appt.getBranchName() + (appt.getBranchAddress() != null ? ", " + appt.getBranchAddress() : "")
                : (appt.getClinicOrLocation() != null ? appt.getClinicOrLocation() : "QueueFlow Service Center");
        long sequence = System.currentTimeMillis() / 1000L;

        return "BEGIN:VCALENDAR\r\n"
                + "VERSION:2.0\r\n"
                + "PRODID:-//QueueFlow//Smart Appointment & Queue Management//EN\r\n"
                + "METHOD:" + method + "\r\n"
                + "BEGIN:VEVENT\r\n"
                + "UID:appt-" + appt.getId() + "@queueflow.app\r\n"
                + "SEQUENCE:" + sequence + "\r\n"
                + "DTSTAMP:" + nowUtc.format(ICS_FORMAT) + "\r\n"
                + "DTSTART:" + startUtc.format(ICS_FORMAT) + "\r\n"
                + "DTEND:" + endUtc.format(ICS_FORMAT) + "\r\n"
                + "SUMMARY:" + escapeIcs("Appointment: " + appt.getProviderName() + " [" + appt.getBookingReference() + "]") + "\r\n"
                + "DESCRIPTION:" + escapeIcs("Booking Ref: " + appt.getBookingReference()
                        + "\\nToken: " + (appt.getTokenCode() != null ? appt.getTokenCode() : "#" + appt.getTokenNumber())
                        + "\\nSpecialization: " + appt.getSpecialization()
                        + "\\nStatus: " + appt.getStatus()) + "\r\n"
                + "LOCATION:" + escapeIcs(location) + "\r\n"
                + "STATUS:" + status + "\r\n"
                + "END:VEVENT\r\n"
                + "END:VCALENDAR\r\n";
    }

    private String enc(String val) {
        return URLEncoder.encode(val != null ? val : "", StandardCharsets.UTF_8);
    }

    private String escapeIcs(String val) {
        if (val == null) return "";
        return val.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;");
    }
}
