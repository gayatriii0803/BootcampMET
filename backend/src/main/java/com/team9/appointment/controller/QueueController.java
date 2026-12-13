package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.queue.CompleteAppointmentRequest;
import com.team9.appointment.dto.queue.CustomerQueueTrackingDto;
import com.team9.appointment.dto.queue.KioskCheckInRequest;
import com.team9.appointment.dto.queue.KioskCheckInResponseDto;
import com.team9.appointment.dto.queue.ProviderQueueOverviewDto;
import com.team9.appointment.dto.queue.PublicQueueBoardDto;
import com.team9.appointment.dto.queue.QrCheckInRequest;
import com.team9.appointment.dto.queue.QrCheckInResponseDto;
import com.team9.appointment.dto.queue.QueueEntryDto;
import com.team9.appointment.dto.queue.QueuePauseRequest;
import com.team9.appointment.dto.queue.TransferQueueRequest;
import com.team9.appointment.dto.queue.UpdateAppointmentPriorityRequest;
import com.team9.appointment.dto.queue.UpdateAppointmentStatusRequest;
import com.team9.appointment.dto.queue.WalkInBookingRequest;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.QueueRealtimeService;
import com.team9.appointment.service.QueueService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/queue")
public class QueueController {

    private final QueueService queueService;
    private final QueueRealtimeService queueRealtimeService;

    public QueueController(QueueService queueService, QueueRealtimeService queueRealtimeService) {
        this.queueService = queueService;
        this.queueRealtimeService = queueRealtimeService;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamQueueUpdates() {
        return queueRealtimeService.subscribe();
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<List<CustomerQueueTrackingDto>>> getMyQueueTracking(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        List<CustomerQueueTrackingDto> list = queueService.getCustomerQueueTracking(currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok("Live queue tracking fetched", list));
    }

    @GetMapping("/appointment/{appointmentId}")
    public ResponseEntity<ApiResponse<CustomerQueueTrackingDto>> getAppointmentQueue(
            @PathVariable Long appointmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        CustomerQueueTrackingDto dto = queueService.getAppointmentQueueTracking(appointmentId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Appointment queue status fetched", dto));
    }

    @GetMapping("/provider")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderQueueOverviewDto>> getProviderQueue(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        ProviderQueueOverviewDto overview = queueService.getProviderQueue(currentUser.getId(), date);
        return ResponseEntity.ok(ApiResponse.ok("Provider queue overview fetched", overview));
    }

    @GetMapping("/public-board")
    public ResponseEntity<ApiResponse<PublicQueueBoardDto>> getPublicQueueBoard(
            @RequestParam Long providerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Public queue board fetched", queueService.getPublicQueueBoard(providerId, date))
        );
    }

    @PostMapping("/kiosk-check-in")
    public ResponseEntity<ApiResponse<KioskCheckInResponseDto>> kioskCheckIn(
            @Valid @RequestBody KioskCheckInRequest request
    ) {
        KioskCheckInResponseDto res = queueService.kioskCheckIn(request);
        return ResponseEntity.ok(ApiResponse.ok(res.getStatusMessage(), res));
    }

    @PatchMapping("/provider/pause")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<ProviderQueueOverviewDto>> toggleQueuePause(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody QueuePauseRequest request
    ) {
        ProviderQueueOverviewDto updated = queueService.pauseProviderQueue(currentUser.getId(), request, currentUser);
        return ResponseEntity.ok(
                ApiResponse.ok(Boolean.TRUE.equals(request.getPaused()) ? "Queue paused" : "Queue resumed", updated)
        );
    }

    @PatchMapping("/appointments/{appointmentId}/self-check-in")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> selfCheckIn(
            @PathVariable Long appointmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        QueueEntryDto updated = queueService.selfCheckInAppointment(appointmentId, currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok("Checked in successfully! You are now in the active queue.", updated));
    }

    @PatchMapping("/appointments/{appointmentId}/check-in")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> checkIn(
            @PathVariable Long appointmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        QueueEntryDto updated = queueService.checkInAppointment(appointmentId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Customer checked in", updated));
    }

    @PatchMapping("/check-in-by-ref")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> checkInByRef(
            @RequestParam String bookingReference,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        QueueEntryDto updated = queueService.checkInByBookingReference(bookingReference, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Customer checked in by booking reference", updated));
    }

    @PostMapping("/qr-scan")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QrCheckInResponseDto>> qrScanCheckIn(
            @Valid @RequestBody QrCheckInRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        QrCheckInResponseDto result = queueService.checkInByQr(request, currentUser);
        return ResponseEntity.ok(ApiResponse.ok(result.getStatusMessage(), result));
    }

    @PostMapping("/walk-in")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> createWalkIn(
            @Valid @RequestBody WalkInBookingRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        QueueEntryDto created = queueService.createWalkInBooking(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Walk-in visitor added to queue", created));
    }

    @PatchMapping("/appointments/{appointmentId}/complete")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> complete(
            @PathVariable Long appointmentId,
            @RequestBody(required = false) @Valid CompleteAppointmentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        QueueEntryDto updated = queueService.completeAppointment(appointmentId, request, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Appointment marked as completed", updated));
    }

    @PatchMapping("/appointments/{appointmentId}/skip")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> skip(
            @PathVariable Long appointmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        QueueEntryDto updated = queueService.skipAppointment(appointmentId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Appointment moved down in queue", updated));
    }

    @PostMapping("/call-next")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> callNext(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        QueueEntryDto next = queueService.callNextCustomer(currentUser.getId(), date, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Now serving Token " + next.getTokenCode(), next));
    }

    @PatchMapping("/appointments/{appointmentId}/status")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> updateStatus(
            @PathVariable Long appointmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UpdateAppointmentStatusRequest request
    ) {
        QueueEntryDto updated = queueService.updateAppointmentStatus(
                appointmentId,
                request.getStatus(),
                currentUser
        );
        return ResponseEntity.ok(ApiResponse.ok("Appointment status updated", updated));
    }

    @PatchMapping("/appointments/{appointmentId}/priority")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> updatePriority(
            @PathVariable Long appointmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UpdateAppointmentPriorityRequest request
    ) {
        QueueEntryDto updated = queueService.updateAppointmentPriority(
                appointmentId,
                request.getPriority(),
                request.getNote(),
                currentUser
        );
        return ResponseEntity.ok(ApiResponse.ok("Appointment priority updated to " + request.getPriority(), updated));
    }

    @PostMapping("/appointments/{appointmentId}/transfer")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryDto>> transferAppointment(
            @PathVariable Long appointmentId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody TransferQueueRequest request
    ) {
        QueueEntryDto updated = queueService.transferAppointmentQueue(appointmentId, request, currentUser);
        return ResponseEntity.ok(ApiResponse.ok(
                "Transferred queue ticket to " + updated.getProviderName() + " (" + updated.getTokenCode() + ")",
                updated
        ));
    }
}
