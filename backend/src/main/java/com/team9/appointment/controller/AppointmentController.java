package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.appointment.CreateAppointmentRequest;
import com.team9.appointment.dto.appointment.CreateRecurringAppointmentRequest;
import com.team9.appointment.dto.appointment.RecurringBookingResultDto;
import com.team9.appointment.dto.appointment.RescheduleAppointmentRequest;
import com.team9.appointment.dto.provider.LeaveAlternativesDto;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.AppointmentService;
import com.team9.appointment.service.EmailNotificationService;
import com.team9.appointment.service.PdfReceiptService;
import com.team9.appointment.service.ProviderLeaveService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final ProviderLeaveService providerLeaveService;
    private final PdfReceiptService pdfReceiptService;
    private EmailNotificationService emailNotificationService;

    public AppointmentController(
            AppointmentService appointmentService,
            ProviderLeaveService providerLeaveService,
            PdfReceiptService pdfReceiptService
    ) {
        this.appointmentService = appointmentService;
        this.providerLeaveService = providerLeaveService;
        this.pdfReceiptService = pdfReceiptService;
    }

    @Autowired(required = false)
    public void setEmailNotificationService(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<AppointmentResponseDto>> bookAppointment(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CreateAppointmentRequest request
    ) {
        AppointmentResponseDto booked = appointmentService.bookAppointment(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Appointment booked successfully", booked));
    }

    @PostMapping("/recurring")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<RecurringBookingResultDto>> bookRecurringSeries(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CreateRecurringAppointmentRequest request
    ) {
        RecurringBookingResultDto result = appointmentService.bookRecurringSeries(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(result.getMessage(), result));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<List<AppointmentResponseDto>>> getMyAppointments(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(required = false) AppointmentStatus status
    ) {
        List<AppointmentResponseDto> list = appointmentService.getMyAppointments(currentUser.getId(), status);
        return ResponseEntity.ok(ApiResponse.ok("Customer appointments fetched", list));
    }

    @GetMapping("/provider")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<List<AppointmentResponseDto>>> getProviderAppointments(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) AppointmentStatus status
    ) {
        List<AppointmentResponseDto> list = appointmentService.getProviderAppointments(currentUser.getId(), date, status);
        return ResponseEntity.ok(ApiResponse.ok("Provider appointments fetched", list));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentResponseDto>> getAppointmentById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Appointment fetched", appointmentService.getAppointmentById(id, currentUser))
        );
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<AppointmentResponseDto>> cancelAppointment(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        AppointmentResponseDto cancelled = appointmentService.cancelAppointment(id, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Appointment cancelled successfully", cancelled));
    }

    @PatchMapping("/{id}/reschedule")
    public ResponseEntity<ApiResponse<AppointmentResponseDto>> rescheduleAppointment(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody RescheduleAppointmentRequest request
    ) {
        AppointmentResponseDto rescheduled = appointmentService.rescheduleAppointment(
                id,
                request.getNewTimeSlotId(),
                currentUser
        );
        return ResponseEntity.ok(ApiResponse.ok("Appointment rescheduled successfully", rescheduled));
    }

    @GetMapping("/{id}/leave-alternatives")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<LeaveAlternativesDto>> getLeaveAlternatives(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok(
                        "Leave alternatives fetched",
                        providerLeaveService.getAlternativesForAppointment(id, currentUser.getId())
                )
        );
    }

    @GetMapping("/{id}/receipt.pdf")
    public ResponseEntity<byte[]> downloadReceiptPdf(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        AppointmentResponseDto appt = appointmentService.getAppointmentById(id, currentUser);
        byte[] pdfBytes = pdfReceiptService.generateReceiptPdf(appt);
        String filename = "QueueFlow-Receipt-" + appt.getBookingReference() + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    @PostMapping("/{id}/resend-email")
    public ResponseEntity<ApiResponse<Boolean>> resendConfirmationEmail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        AppointmentResponseDto appt = appointmentService.getAppointmentById(id, currentUser);
        boolean sent = emailNotificationService != null
                && emailNotificationService.resendBookingConfirmationTicket(appt);
        String msg = sent
                ? "Confirmation ticket email sent to " + appt.getCustomerEmail()
                : "Email gateway is not configured yet (set RESEND_API_KEY + MAIL_FROM or Gmail SMTP credentials on server).";
        return ResponseEntity.ok(ApiResponse.ok(msg, sent));
    }
}
