package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.intelligence.ArrivalEstimateDto;
import com.team9.appointment.dto.intelligence.ArrivalEstimateRequest;
import com.team9.appointment.dto.intelligence.CrowdOverviewDto;
import com.team9.appointment.dto.intelligence.DigitalQueueTwinDto;
import com.team9.appointment.dto.intelligence.FeedbackIntelligenceDto;
import com.team9.appointment.dto.intelligence.ProviderCrowdInsightDto;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.AppointmentReminderSchedulerService;
import com.team9.appointment.service.ArrivalAssistanceService;
import com.team9.appointment.service.FeedbackIntelligenceService;
import com.team9.appointment.service.PredictiveIntelligenceService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/intelligence")
public class IntelligenceController {

    private final PredictiveIntelligenceService intelligenceService;
    private final ArrivalAssistanceService arrivalAssistanceService;
    private final FeedbackIntelligenceService feedbackIntelligenceService;
    private final AppointmentReminderSchedulerService reminderSchedulerService;

    public IntelligenceController(
            PredictiveIntelligenceService intelligenceService,
            ArrivalAssistanceService arrivalAssistanceService,
            FeedbackIntelligenceService feedbackIntelligenceService,
            AppointmentReminderSchedulerService reminderSchedulerService
    ) {
        this.intelligenceService = intelligenceService;
        this.arrivalAssistanceService = arrivalAssistanceService;
        this.feedbackIntelligenceService = feedbackIntelligenceService;
        this.reminderSchedulerService = reminderSchedulerService;
    }

    @GetMapping("/crowd/providers")
    public ResponseEntity<ApiResponse<List<ProviderCrowdInsightDto>>> getProviderCrowdInsights(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) String department
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Smart crowd and workload insights fetched",
                intelligenceService.getProviderCrowdAndWorkloadInsights(date, branchId, department)
        ));
    }

    @GetMapping("/crowd/overview")
    @PreAuthorize("hasAnyRole('ADMIN','PROVIDER')")
    public ResponseEntity<ApiResponse<CrowdOverviewDto>> getCrowdAndWorkloadOverview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Crowd forecast and workload balancing overview fetched",
                intelligenceService.getCrowdAndWorkloadOverview(date)
        ));
    }

    @GetMapping("/workload")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<CrowdOverviewDto.WorkloadRecommendation>>> getWorkloadRecommendations(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Workload balancing recommendations fetched",
                intelligenceService.getCrowdAndWorkloadOverview(date).getWorkloadRecommendations()
        ));
    }

    @GetMapping("/digital-twin")
    @PreAuthorize("hasAnyRole('ADMIN','PROVIDER')")
    public ResponseEntity<ApiResponse<DigitalQueueTwinDto>> getDigitalQueueTwin(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long branchId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Digital Queue Twin snapshot fetched",
                intelligenceService.getDigitalQueueTwin(date, branchId)
        ));
    }

    @GetMapping("/iot-display")
    public ResponseEntity<ApiResponse<DigitalQueueTwinDto>> getIotDisplayFeed(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long branchId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "IoT Digital Queue Display feed fetched",
                intelligenceService.getDigitalQueueTwin(date, branchId)
        ));
    }

    @PostMapping("/arrival-estimate")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public ResponseEntity<ApiResponse<ArrivalEstimateDto>> estimateArrival(
            @Valid @RequestBody ArrivalEstimateRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Arrival assistance calculated",
                arrivalAssistanceService.estimateArrival(request, currentUser)
        ));
    }

    @GetMapping("/feedback")
    @PreAuthorize("hasAnyRole('ADMIN','PROVIDER')")
    public ResponseEntity<ApiResponse<FeedbackIntelligenceDto>> getFeedbackIntelligence(
            @RequestParam(required = false) Long providerId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Feedback intelligence fetched",
                feedbackIntelligenceService.analyzeFeedback(providerId)
        ));
    }

    @PostMapping("/automation/run-reminders")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerReminderRun() {
        int dispatched = reminderSchedulerService.dispatchUpcomingReminders();
        return ResponseEntity.ok(ApiResponse.ok(
                "Reminder automation run completed",
                Map.of("dispatchedCount", dispatched)
        ));
    }
}
