package com.team9.appointment.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team9.appointment.config.SecurityConfig;
import com.team9.appointment.dto.admin.AdminStatsDto;
import com.team9.appointment.dto.auth.DependentProfileDto;
import com.team9.appointment.dto.auth.UserSummaryDto;
import com.team9.appointment.dto.payment.PromoCouponDto;
import com.team9.appointment.dto.queue.KioskCheckInResponseDto;
import com.team9.appointment.dto.queue.ProviderQueueOverviewDto;
import com.team9.appointment.dto.queue.QueueEntryDto;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.GlobalExceptionHandler;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.security.CustomUserDetailsService;
import com.team9.appointment.security.JwtAuthFilter;
import com.team9.appointment.security.JwtUtil;
import com.team9.appointment.security.RestAccessDeniedHandler;
import com.team9.appointment.security.RestAuthEntryPoint;
import com.team9.appointment.service.AdminService;
import com.team9.appointment.service.AppointmentReminderSchedulerService;
import com.team9.appointment.service.ArrivalAssistanceService;
import com.team9.appointment.service.AuditLogService;
import com.team9.appointment.service.AuthService;
import com.team9.appointment.service.DependentService;
import com.team9.appointment.service.FeedbackIntelligenceService;
import com.team9.appointment.service.LoyaltyService;
import com.team9.appointment.service.NoShowService;
import com.team9.appointment.service.PaymentService;
import com.team9.appointment.service.PredictiveIntelligenceService;
import com.team9.appointment.service.PromoCouponService;
import com.team9.appointment.service.ProviderLeaveService;
import com.team9.appointment.service.ProviderService;
import com.team9.appointment.service.QueueRealtimeService;
import com.team9.appointment.service.QueueService;
import com.team9.appointment.service.RecommendationService;
import com.team9.appointment.service.ReviewService;
import com.team9.appointment.service.WaitlistService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

@WebMvcTest(controllers = {
        HealthController.class,
        AuthController.class,
        AdminController.class,
        LoyaltyController.class,
        PaymentController.class,
        ProviderController.class,
        IntelligenceController.class,
        PromoCouponController.class,
        QueueController.class,
        DependentController.class,
        RecommendationController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        JwtUtil.class,
        RestAuthEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ApiControllerSecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    @MockitoBean private CustomUserDetailsService userDetailsService;
    @MockitoBean private AuthService authService;
    @MockitoBean private AdminService adminService;
    @MockitoBean private AuditLogService auditLogService;
    @MockitoBean private WaitlistService waitlistService;
    @MockitoBean private NoShowService noShowService;
    @MockitoBean private ReviewService reviewService;
    @MockitoBean private LoyaltyService loyaltyService;
    @MockitoBean private PaymentService paymentService;
    @MockitoBean private ProviderService providerService;
    @MockitoBean private ProviderLeaveService providerLeaveService;
    @MockitoBean private PredictiveIntelligenceService intelligenceService;
    @MockitoBean private ArrivalAssistanceService arrivalAssistanceService;
    @MockitoBean private FeedbackIntelligenceService feedbackIntelligenceService;
    @MockitoBean private AppointmentReminderSchedulerService reminderSchedulerService;
    @MockitoBean private PromoCouponService promoCouponService;
    @MockitoBean private QueueService queueService;
    @MockitoBean private QueueRealtimeService queueRealtimeService;
    @MockitoBean private DependentService dependentService;
    @MockitoBean private RecommendationService recommendationService;

    private String customerJwt;
    private String providerJwt;
    private String adminJwt;

    @BeforeEach
    void setUp() {
        User customer = new User();
        customer.setId(10L);
        customer.setFullName("Customer QA");
        customer.setEmail("cust@test.com");
        customer.setPasswordHash("hashed");
        customer.setRole(Role.CUSTOMER);
        customer.setIsActive(true);

        User admin = new User();
        admin.setId(1L);
        admin.setFullName("Admin QA");
        admin.setEmail("admin@test.com");
        admin.setPasswordHash("hashed");
        admin.setRole(Role.ADMIN);
        admin.setIsActive(true);

        User provider = new User();
        provider.setId(20L);
        provider.setFullName("Provider QA");
        provider.setEmail("prov@test.com");
        provider.setPasswordHash("hashed");
        provider.setRole(Role.PROVIDER);
        provider.setIsActive(true);

        CustomUserDetails custDetails = new CustomUserDetails(customer);
        CustomUserDetails provDetails = new CustomUserDetails(provider);
        CustomUserDetails adminDetails = new CustomUserDetails(admin);

        when(userDetailsService.loadUserByUsername("cust@test.com")).thenReturn(custDetails);
        when(userDetailsService.loadUserByUsername("prov@test.com")).thenReturn(provDetails);
        when(userDetailsService.loadUserByUsername("admin@test.com")).thenReturn(adminDetails);

        customerJwt = jwtUtil.generateToken(custDetails);
        providerJwt = jwtUtil.generateToken(provDetails);
        adminJwt = jwtUtil.generateToken(adminDetails);
    }

    @Test
    void healthAndRegistrationReturnExpectedStatusesAndValidationErrors() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 405 Method Not Allowed on POST /api/health
        mockMvc.perform(post("/api/health"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.success").value(false));

        // 201 Created on valid registration (no auto JWT issued)
        UserSummaryDto regSummary = new UserSummaryDto(44L, "New User", "new@test.com", "9876543210", Role.CUSTOMER, true, null);
        when(authService.register(any())).thenReturn(regSummary);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"New User\",\"email\":\"new@test.com\",\"password\":\"Password123\",\"phone\":\"9876543210\",\"role\":\"CUSTOMER\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").doesNotExist());

        // 400 Bad Request on invalid/short password or missing fields
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"email\":\"bad-email\",\"password\":\"12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.password").exists());

        // 409 Conflict on duplicate email
        when(authService.register(any())).thenThrow(new ConflictException("An account with this email already exists"));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Dup\",\"email\":\"dup@test.com\",\"password\":\"Password123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void authenticationAndRoleBasedAccessControlReturn401And403And404Properly() throws Exception {
        // 401 on wrong login credentials
        when(authService.login(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cust@test.com\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        // 401 when unauthenticated accessing private endpoints (including fixed /api/providers/me/leaves!)
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/providers/me/leaves")).andExpect(status().isUnauthorized());

        // 403 Forbidden when CUSTOMER hits ADMIN endpoint
        mockMvc.perform(get("/api/admin/stats")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        // 200 OK when ADMIN hits ADMIN endpoint
        AdminStatsDto stats = new AdminStatsDto();
        stats.setTotalUsers(5);
        when(adminService.getDashboardStats()).thenReturn(stats);
        mockMvc.perform(get("/api/admin/stats")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalUsers").value(5));

        // 404 Not Found on nonexistent route (fixed from former 500!)
        mockMvc.perform(get("/api/does-not-exist")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void validatesPaymentLoyaltyPayloadsAndStaleJwtGracefully() throws Exception {
        // 400 Bad Request on missing fields in /api/loyalty/admin/adjust (fixed from former 500!)
        mockMvc.perform(post("/api/loyalty/admin/adjust")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // 400 Bad Request on missing appointmentId in /api/payments/orders (regression)
        when(paymentService.createOrder(eq(null), eq(10L)))
                .thenThrow(new com.team9.appointment.exception.BadRequestException("Appointment ID is required"));
        mockMvc.perform(post("/api/payments/orders")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        // Stale JWT referencing deleted user safely clears context and yields 401 instead of 500
        User deleted = new User();
        deleted.setId(999L);
        deleted.setEmail("deleted@test.com");
        deleted.setRole(Role.CUSTOMER);
        deleted.setIsActive(true);
        String staleToken = jwtUtil.generateToken(new CustomUserDetails(deleted));
        when(userDetailsService.loadUserByUsername("deleted@test.com"))
                .thenThrow(new UsernameNotFoundException("Not found"));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + staleToken))
                .andExpect(status().isUnauthorized());

        // Public crowd & IoT endpoints permit access
        when(intelligenceService.getProviderCrowdAndWorkloadInsights(any(), any(), any())).thenReturn(List.of());
        mockMvc.perform(get("/api/intelligence/crowd/providers"))
                .andExpect(status().isOk());
    }

    @Test
    void forgotAndResetPasswordEndpointsArePublicAndValidateInputs() throws Exception {
        doNothing().when(authService).requestPasswordReset(any());
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cust@test.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(authService).requestPasswordReset(any());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cust@test.com\",\"otpCode\":\"12\",\"newPassword\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        doNothing().when(authService).resetPassword(any());
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cust@test.com\",\"otpCode\":\"123456\",\"newPassword\":\"NewPass123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(authService).resetPassword(any());
    }

    @Test
    void kioskCouponsAndProviderQueuePauseSecurityRulesWorkProperly() throws Exception {
        // Kiosk & active coupons are public
        KioskCheckInResponseDto kioskRes = new KioskCheckInResponseDto();
        kioskRes.setTokenCode("A001");
        kioskRes.setStatusMessage("Checked in");
        when(queueService.kioskCheckIn(any())).thenReturn(kioskRes);
        mockMvc.perform(post("/api/queue/kiosk-check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingReference\":\"T9-20261213-ABCD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenCode").value("A001"));

        when(promoCouponService.listActivePublicCoupons()).thenReturn(List.of());
        mockMvc.perform(get("/api/coupons/active")).andExpect(status().isOk());

        // Coupon creation requires ADMIN (403 for CUSTOMER, 201 for ADMIN)
        mockMvc.perform(post("/api/coupons/admin")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"TEST20\",\"discountPercent\":20}"))
                .andExpect(status().isForbidden());

        PromoCouponDto couponDto = new PromoCouponDto();
        couponDto.setCode("TEST20");
        when(promoCouponService.createCoupon(any(), any())).thenReturn(couponDto);
        mockMvc.perform(post("/api/coupons/admin")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"TEST20\",\"discountPercent\":20}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("TEST20"));

        // Queue pause requires PROVIDER (403 for CUSTOMER, 200 for PROVIDER)
        mockMvc.perform(patch("/api/queue/provider/pause")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paused\":true}"))
                .andExpect(status().isForbidden());

        ProviderQueueOverviewDto pausedOverview = new ProviderQueueOverviewDto();
        pausedOverview.setQueuePaused(true);
        when(queueService.pauseProviderQueue(eq(20L), any(), any())).thenReturn(pausedOverview);
        mockMvc.perform(patch("/api/queue/provider/pause")
                        .header("Authorization", "Bearer " + providerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paused\":true,\"message\":\"Short break\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.queuePaused").value(true));
    }

    @Test
    void dependentsRecommendationsTransferAndTamperedJwtSecurityChecks() throws Exception {
        // Public recommendations endpoint
        when(recommendationService.getRecommendations(any(), any(), any(), any(), any(), eq(6))).thenReturn(List.of());
        mockMvc.perform(get("/api/recommendations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Dependents require CUSTOMER role
        mockMvc.perform(get("/api/dependents/my")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dependents/my").header("Authorization", "Bearer " + providerJwt))
                .andExpect(status().isForbidden());
        DependentProfileDto dep = new DependentProfileDto();
        dep.setId(5L);
        dep.setFullName("Aarav Jr");
        dep.setRelationship("Child");
        when(dependentService.getMyDependents(10L)).thenReturn(List.of(dep));
        mockMvc.perform(get("/api/dependents/my").header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].fullName").value("Aarav Jr"));

        // Queue transfer requires PROVIDER or ADMIN and validates targetProviderId
        mockMvc.perform(post("/api/queue/appointments/10/transfer")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetProviderId\":2}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/queue/appointments/10/transfer")
                        .header("Authorization", "Bearer " + providerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        QueueEntryDto transferred = new QueueEntryDto();
        transferred.setProviderName("Dr. Vikram");
        transferred.setTokenCode("A007");
        when(queueService.transferAppointmentQueue(eq(10L), any(), any())).thenReturn(transferred);
        mockMvc.perform(post("/api/queue/appointments/10/transfer")
                        .header("Authorization", "Bearer " + providerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetProviderId\":2,\"reason\":\"Balance load\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenCode").value("A007"));

        // Tampered JWT yields 401 Unauthorized
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer invalid.jwt.signature"))
                .andExpect(status().isUnauthorized());
    }
}
