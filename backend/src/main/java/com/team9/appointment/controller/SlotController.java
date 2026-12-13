package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.slot.CreateTimeSlotRequest;
import com.team9.appointment.dto.slot.GenerateScheduleRangeRequest;
import com.team9.appointment.dto.slot.GenerateSlotsRequest;
import com.team9.appointment.dto.slot.ProviderCalendarMonthDto;
import com.team9.appointment.dto.slot.TimeSlotResponseDto;
import com.team9.appointment.dto.slot.UpdateSlotStatusRequest;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.SlotService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/slots")
public class SlotController {

    private final SlotService slotService;

    public SlotController(SlotService slotService) {
        this.slotService = slotService;
    }

    @GetMapping("/{slotId}")
    public ResponseEntity<ApiResponse<TimeSlotResponseDto>> getSlotById(@PathVariable Long slotId) {
        return ResponseEntity.ok(ApiResponse.ok("Time slot fetched", slotService.getSlotById(slotId)));
    }

    @GetMapping("/provider/{providerId}")
    public ResponseEntity<ApiResponse<List<TimeSlotResponseDto>>> getProviderSlots(
            @PathVariable Long providerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        List<TimeSlotResponseDto> slots = slotService.getSlotsByProvider(providerId, date);
        return ResponseEntity.ok(ApiResponse.ok("Time slots fetched", slots));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<List<TimeSlotResponseDto>>> getMySlots(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        List<TimeSlotResponseDto> slots = slotService.getMySlots(currentUser.getId(), date);
        return ResponseEntity.ok(ApiResponse.ok("My time slots fetched", slots));
    }

    @PostMapping
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<TimeSlotResponseDto>> createSlot(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CreateTimeSlotRequest request
    ) {
        TimeSlotResponseDto created = slotService.createSlot(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Time slot created", created));
    }

    @PostMapping("/generate")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<List<TimeSlotResponseDto>>> generateSlots(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody GenerateSlotsRequest request
    ) {
        List<TimeSlotResponseDto> generated = slotService.generateSlots(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(generated.size() + " time slots generated", generated));
    }

    @PatchMapping("/{slotId}/status")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<TimeSlotResponseDto>> updateSlotStatus(
            @PathVariable Long slotId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UpdateSlotStatusRequest request
    ) {
        TimeSlotResponseDto updated = slotService.updateSlotStatus(slotId, request.getStatus(), currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Slot status updated", updated));
    }

    @GetMapping("/provider/{providerId}/calendar")
    public ResponseEntity<ApiResponse<ProviderCalendarMonthDto>> getProviderCalendar(
            @PathVariable Long providerId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month
    ) {
        ProviderCalendarMonthDto calendar = slotService.getProviderCalendarMonth(providerId, year, month);
        return ResponseEntity.ok(ApiResponse.ok("Provider calendar month fetched", calendar));
    }

    @PostMapping("/generate-schedule")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<List<TimeSlotResponseDto>>> generateScheduleFromSettings(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody GenerateScheduleRangeRequest request
    ) {
        List<TimeSlotResponseDto> generated = slotService.generateScheduleFromSettings(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(generated.size() + " schedule slots generated", generated));
    }

    @DeleteMapping("/{slotId}")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteSlot(
            @PathVariable Long slotId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        slotService.deleteSlot(slotId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Slot deleted", null));
    }
}
