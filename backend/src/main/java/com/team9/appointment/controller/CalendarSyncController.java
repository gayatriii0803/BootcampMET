package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.calendar.CalendarLinksDto;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.AppointmentService;
import com.team9.appointment.service.CalendarSyncService;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/calendar")
public class CalendarSyncController {

    private final AppointmentService appointmentService;
    private final CalendarSyncService calendarSyncService;

    public CalendarSyncController(
            AppointmentService appointmentService,
            CalendarSyncService calendarSyncService
    ) {
        this.appointmentService = appointmentService;
        this.calendarSyncService = calendarSyncService;
    }

    @GetMapping("/appointments/{id}/links")
    public ResponseEntity<ApiResponse<CalendarLinksDto>> getCalendarLinks(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        AppointmentResponseDto appt = appointmentService.getAppointmentById(id, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Calendar links generated", calendarSyncService.buildCalendarLinks(appt)));
    }

    @GetMapping("/appointments/{id}/ics")
    public ResponseEntity<byte[]> downloadAppointmentIcs(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        AppointmentResponseDto appt = appointmentService.getAppointmentById(id, currentUser);
        byte[] bytes = calendarSyncService.buildIcsContent(appt).getBytes(StandardCharsets.UTF_8);
        String filename = "TEAM9-" + appt.getBookingReference() + ".ics";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/calendar; charset=utf-8"))
                .body(bytes);
    }
}
