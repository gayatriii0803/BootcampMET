package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.admin.AdminAnalyticsDto;
import com.team9.appointment.dto.admin.AdminQueueDashboardDto;
import com.team9.appointment.dto.admin.AdminStatsDto;
import com.team9.appointment.dto.admin.AuditLogDto;
import com.team9.appointment.dto.admin.BroadcastNotificationRequest;
import com.team9.appointment.dto.admin.CustomerRiskDto;
import com.team9.appointment.dto.admin.DailyAnalyticsDto;
import com.team9.appointment.dto.admin.ModerateReviewRequest;
import com.team9.appointment.dto.admin.NoShowAnalyticsDto;
import com.team9.appointment.dto.admin.NoShowPolicyRequest;
import com.team9.appointment.dto.admin.ProviderLeaderboardDto;
import com.team9.appointment.dto.admin.UserRestrictionRequest;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.auth.UserSummaryDto;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.dto.review.ReviewResponseDto;
import com.team9.appointment.dto.waitlist.WaitlistResponseDto;
import com.team9.appointment.entity.enums.WaitingListStatus;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.AdminService;
import com.team9.appointment.service.AuditLogService;
import com.team9.appointment.service.EmailNotificationService;
import com.team9.appointment.service.NoShowService;
import com.team9.appointment.service.ReviewService;
import com.team9.appointment.service.WaitlistService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final AuditLogService auditLogService;
    private final WaitlistService waitlistService;
    private final NoShowService noShowService;
    private final ReviewService reviewService;
    private EmailNotificationService emailNotificationService;

    @Autowired(required = false)
    public void setEmailNotificationService(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    public AdminController(
            AdminService adminService,
            AuditLogService auditLogService,
            WaitlistService waitlistService,
            NoShowService noShowService,
            ReviewService reviewService
    ) {
        this.adminService = adminService;
        this.auditLogService = auditLogService;
        this.waitlistService = waitlistService;
        this.noShowService = noShowService;
        this.reviewService = reviewService;
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<AdminStatsDto>> getStats() {
        return ResponseEntity.ok(ApiResponse.ok("Admin stats fetched", adminService.getDashboardStats()));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<UserSummaryDto>>> getAllUsers() {
        return ResponseEntity.ok(ApiResponse.ok("Users fetched", adminService.getAllUsers()));
    }

    @PatchMapping("/users/{userId}/status")
    public ResponseEntity<ApiResponse<UserSummaryDto>> updateUserStatus(
            @PathVariable Long userId,
            @RequestBody Map<String, Boolean> body,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        boolean isActive = Boolean.TRUE.equals(body.get("isActive"));
        return ResponseEntity.ok(
                ApiResponse.ok("User status updated", adminService.toggleUserStatus(userId, isActive, currentAdmin.getId()))
        );
    }

    @GetMapping("/providers")
    public ResponseEntity<ApiResponse<List<ProviderResponseDto>>> getAllProviders() {
        return ResponseEntity.ok(ApiResponse.ok("Providers fetched", adminService.getAllProviders()));
    }

    @PatchMapping("/providers/{providerId}/availability")
    public ResponseEntity<ApiResponse<ProviderResponseDto>> updateProviderAvailability(
            @PathVariable Long providerId,
            @RequestBody Map<String, Boolean> body
    ) {
        boolean isAvailable = Boolean.TRUE.equals(body.get("isAvailable"));
        return ResponseEntity.ok(
                ApiResponse.ok(
                        "Provider availability updated",
                        adminService.toggleProviderAvailability(providerId, isAvailable)
                )
        );
    }

    @GetMapping("/appointments")
    public ResponseEntity<ApiResponse<List<AppointmentResponseDto>>> getAllAppointments() {
        return ResponseEntity.ok(ApiResponse.ok("Appointments fetched", adminService.getAllAppointments()));
    }

    @GetMapping("/queues")
    public ResponseEntity<ApiResponse<List<AppointmentResponseDto>>> monitorQueues(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Active queues fetched", adminService.monitorQueues(date)));
    }

    @GetMapping("/queue-dashboard")
    public ResponseEntity<ApiResponse<AdminQueueDashboardDto>> getQueueDashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Admin queue dashboard fetched", adminService.getQueueDashboard(date)));
    }

    @GetMapping("/analytics/weekly")
    public ResponseEntity<ApiResponse<List<DailyAnalyticsDto>>> getWeeklyAnalytics() {
        return ResponseEntity.ok(ApiResponse.ok("Weekly analytics fetched", adminService.getWeeklyAnalytics()));
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<ApiResponse<List<ProviderLeaderboardDto>>> getLeaderboard() {
        return ResponseEntity.ok(ApiResponse.ok("Leaderboard fetched", adminService.getProviderLeaderboard()));
    }

    @PostMapping("/broadcast")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> broadcast(
            @Valid @RequestBody BroadcastNotificationRequest request
    ) {
        int sent = adminService.broadcastNotification(request);
        return ResponseEntity.ok(ApiResponse.ok("Broadcast sent to " + sent + " active users", Map.of("sentCount", sent)));
    }

    @GetMapping("/analytics/advanced")
    public ResponseEntity<ApiResponse<AdminAnalyticsDto>> getAdvancedAnalytics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long providerId
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok(
                        "Advanced analytics fetched",
                        adminService.getAdvancedAnalytics(startDate, endDate, providerId)
                )
        );
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<ApiResponse<List<AuditLogDto>>> getAuditLogs(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String actionType,
            @RequestParam(required = false) String q
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok(
                        "Audit logs fetched",
                        auditLogService.searchLogs(startDate, endDate, userId, actionType, q)
                )
        );
    }

    @GetMapping("/waitlist")
    public ResponseEntity<ApiResponse<List<WaitlistResponseDto>>> getAllWaitlist(
            @RequestParam(required = false) WaitingListStatus status
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Waitlist entries fetched", waitlistService.getAllWaitlistForAdmin(status))
        );
    }

    @DeleteMapping("/waitlist/{id}")
    public ResponseEntity<ApiResponse<Void>> cancelWaitlistByAdmin(@PathVariable Long id) {
        waitlistService.adminCancelWaitlist(id);
        return ResponseEntity.ok(ApiResponse.ok("Waitlist entry cancelled", null));
    }

    @GetMapping("/priority-queue")
    public ResponseEntity<ApiResponse<List<AppointmentResponseDto>>> getPriorityQueue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Priority queue fetched", adminService.getPriorityQueueMonitoring(date))
        );
    }

    @GetMapping("/no-show-analytics")
    public ResponseEntity<ApiResponse<NoShowAnalyticsDto>> getNoShowAnalytics() {
        return ResponseEntity.ok(ApiResponse.ok("No-show analytics fetched", noShowService.getNoShowAnalytics()));
    }

    @PutMapping("/no-show-policy")
    public ResponseEntity<ApiResponse<NoShowAnalyticsDto>> updateNoShowPolicy(
            @Valid @RequestBody NoShowPolicyRequest request,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("No-show restriction policy updated", noShowService.updatePolicy(request, currentAdmin))
        );
    }

    @PatchMapping("/users/{userId}/restriction")
    public ResponseEntity<ApiResponse<CustomerRiskDto>> updateUserRestriction(
            @PathVariable Long userId,
            @Valid @RequestBody UserRestrictionRequest request,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("User booking restriction updated",
                        noShowService.updateUserRestriction(userId, request, currentAdmin))
        );
    }

    @GetMapping("/reviews")
    public ResponseEntity<ApiResponse<List<ReviewResponseDto>>> getAllReviews() {
        return ResponseEntity.ok(ApiResponse.ok("All reviews fetched", reviewService.getAllReviewsForAdmin()));
    }

    @PatchMapping("/reviews/{id}/moderate")
    public ResponseEntity<ApiResponse<ReviewResponseDto>> moderateReview(
            @PathVariable Long id,
            @RequestBody ModerateReviewRequest request,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        boolean visible = request.getVisible() == null || request.getVisible();
        return ResponseEntity.ok(
                ApiResponse.ok("Review moderation saved",
                        reviewService.moderateReview(id, visible, request.getModerationNote(), currentAdmin))
        );
    }

    @DeleteMapping("/reviews/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteReview(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        reviewService.deleteReview(id, currentAdmin);
        return ResponseEntity.ok(ApiResponse.ok("Review removed", null));
    }

    @GetMapping("/email-status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getEmailStatus() {
        Map<String, Object> status = emailNotificationService != null
                ? emailNotificationService.getEmailConfigurationStatus()
                : Map.of("enabled", false, "configured", false, "activeDriver", "UNCONFIGURED");
        return ResponseEntity.ok(ApiResponse.ok("Email configuration status fetched", status));
    }

    @PostMapping("/test-email")
    public ResponseEntity<ApiResponse<Boolean>> sendTestEmail(@RequestBody Map<String, String> body) {
        String recipient = body != null ? body.get("email") : null;
        if (recipient == null || recipient.isBlank() || !recipient.contains("@")) {
            throw new com.team9.appointment.exception.BadRequestException("Valid recipient email address is required");
        }
        boolean sent = emailNotificationService != null && emailNotificationService.sendTestEmail(recipient.trim());
        String msg = sent
                ? "Test confirmation email sent to " + recipient.trim()
                : "Could not deliver test email. Verify RESEND_API_KEY or MAIL_USERNAME/MAIL_PASSWORD settings.";
        return ResponseEntity.ok(ApiResponse.ok(msg, sent));
    }
}
