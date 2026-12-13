package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.branch.BranchResponseDto;
import com.team9.appointment.dto.branch.CreateBranchRequest;
import com.team9.appointment.dto.calendar.CalendarLinksDto;
import com.team9.appointment.dto.loyalty.LoyaltyOverviewDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.payment.PaymentOrderResponseDto;
import com.team9.appointment.dto.payment.PaymentTransactionDto;
import com.team9.appointment.dto.payment.PaymentVerifyRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.LoyaltyRule;
import com.team9.appointment.entity.LoyaltyTransaction;
import com.team9.appointment.entity.PaymentTransaction;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.PaymentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.BranchRepository;
import com.team9.appointment.repository.LoyaltyRuleRepository;
import com.team9.appointment.repository.LoyaltyTransactionRepository;
import com.team9.appointment.repository.PaymentTransactionRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class Phase4FeaturesTest {

    @Mock private BranchRepository branchRepository;
    @Mock private ProviderRepository providerRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private PaymentTransactionRepository paymentRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private LoyaltyRuleRepository loyaltyRuleRepository;
    @Mock private LoyaltyTransactionRepository loyaltyTransactionRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;

    private User customer;
    private Provider provider;
    private Branch branch;
    private Appointment appt;

    @BeforeEach
    void setUp() {
        customer = new User();
        customer.setId(101L);
        customer.setFullName("Aarav Sharma");
        customer.setEmail("aarav@test.com");
        customer.setRole(Role.CUSTOMER);
        customer.setLoyaltyPointsBalance(0);

        branch = new Branch();
        branch.setId(10L);
        branch.setName("Downtown Medical Branch");
        branch.setCode("BR-DTN");
        branch.setAddress("12 MG Road");
        branch.setCity("Bengaluru");

        User provUser = new User();
        provUser.setId(20L);
        provUser.setFullName("Dr. Priya Nair");
        provUser.setRole(Role.PROVIDER);

        provider = new Provider();
        provider.setId(5L);
        provider.setUser(provUser);
        provider.setBranch(branch);
        provider.setSpecialization("Cardiology");
        provider.setConsultationFee(new BigDecimal("600.00"));

        TimeSlot slot = new TimeSlot();
        slot.setId(77L);
        slot.setProvider(provider);
        slot.setSlotDate(LocalDate.of(2026, 12, 16));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));

        appt = new Appointment();
        appt.setId(300L);
        appt.setBookingReference("T9-20261216-PAY");
        appt.setCustomer(customer);
        appt.setProvider(provider);
        appt.setTimeSlot(slot);
        appt.setBranch(branch);
        appt.setTokenNumber(4);
        appt.setStatus(AppointmentStatus.BOOKED);
        appt.setPaymentStatus(PaymentStatus.UNPAID);
    }

    @Test
    void branchService_createsBranchAndBlocksUnsafeDeletion() {
        BranchService branchService = new BranchService(
                branchRepository, providerRepository, appointmentRepository, auditLogService);
        CustomUserDetails admin = mock(CustomUserDetails.class);

        CreateBranchRequest req = new CreateBranchRequest();
        req.setName("Downtown Medical Branch");
        req.setCode("br-dtn");
        req.setAddress("12 MG Road");
        req.setCity("Bengaluru");

        when(branchRepository.existsByCodeIgnoreCase("BR-DTN")).thenReturn(false);
        when(branchRepository.save(any(Branch.class))).thenAnswer(inv -> {
            Branch b = inv.getArgument(0);
            b.setId(10L);
            return b;
        });

        BranchResponseDto created = branchService.createBranch(req, admin);
        assertEquals("BR-DTN", created.getCode());
        verify(auditLogService).log(eq(admin), eq("BRANCH_CREATED"), eq("BRANCH"), eq(10L), eq("BR-DTN"), any());

        // Safe delete fails when providers are still assigned
        when(branchRepository.findById(10L)).thenReturn(Optional.of(branch));
        when(providerRepository.countByBranchId(10L)).thenReturn(2L);
        assertThrows(ConflictException.class, () -> branchService.deleteBranch(10L, admin));
        verify(branchRepository, never()).delete(any());
    }

    @Test
    void paymentService_requiresConfigAndVerifiesHmacSha256Signature() {
        // 1. Unconfigured Razorpay keys must NOT pretend payment succeeded
        PaymentService unconfigured = new PaymentService(
                "", "", paymentRepository, appointmentRepository, auditLogService,
                eventPublisher, mock(HttpClient.class), new ObjectMapper());
        when(appointmentRepository.findByIdWithDetails(300L)).thenReturn(Optional.of(appt));
        when(paymentRepository.existsByAppointmentIdAndStatus(300L, PaymentStatus.SUCCESS)).thenReturn(false);

        PaymentOrderResponseDto unconfOrder = unconfigured.createOrder(300L, 101L);
        assertFalse(unconfOrder.isRazorpayConfigured());
        assertEquals(PaymentStatus.UNPAID, appt.getPaymentStatus());

        // 2. Signature verification with configured test secret
        String secret = "rzp_test_secret_12345";
        PaymentService configured = new PaymentService(
                "rzp_test_key_123", secret, paymentRepository, appointmentRepository,
                auditLogService, eventPublisher, mock(HttpClient.class), new ObjectMapper());

        PaymentTransaction tx = new PaymentTransaction();
        tx.setId(90L);
        tx.setAppointment(appt);
        tx.setCustomer(customer);
        tx.setProvider(provider);
        tx.setReceiptNumber("RCP-T9-1");
        tx.setRazorpayOrderId("order_abc123");
        tx.setAmount(new BigDecimal("600.00"));
        tx.setStatus(PaymentStatus.PENDING);

        when(paymentRepository.findByRazorpayOrderId("order_abc123")).thenReturn(Optional.of(tx));
        when(paymentRepository.save(any(PaymentTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        // Bad signature rejected
        PaymentVerifyRequest badReq = new PaymentVerifyRequest();
        badReq.setAppointmentId(300L);
        badReq.setRazorpayOrderId("order_abc123");
        badReq.setRazorpayPaymentId("pay_xyz");
        badReq.setRazorpaySignature("tampered_sig");
        assertThrows(BadRequestException.class, () -> configured.verifyPayment(badReq, 101L));

        // Genuine HMAC-SHA256 signature accepted
        tx.setStatus(PaymentStatus.PENDING);
        PaymentVerifyRequest goodReq = new PaymentVerifyRequest();
        goodReq.setAppointmentId(300L);
        goodReq.setRazorpayOrderId("order_abc123");
        goodReq.setRazorpayPaymentId("pay_xyz");
        goodReq.setRazorpaySignature(PaymentService.hmacSha256Hex("order_abc123|pay_xyz", secret));

        PaymentTransactionDto verified = configured.verifyPayment(goodReq, 101L);
        assertEquals(PaymentStatus.SUCCESS, verified.getStatus());
        assertEquals(PaymentStatus.SUCCESS, appt.getPaymentStatus());
        verify(eventPublisher).publishEvent(any(AppointmentSmsEvent.class));
    }

    @Test
    void loyaltyService_awardsOnceOnCompletedAndBlocksCancelledAndRedeems() {
        LoyaltyService loyaltyService = new LoyaltyService(
                loyaltyRuleRepository, loyaltyTransactionRepository, userRepository, notificationService, auditLogService);

        LoyaltyRule rules = new LoyaltyRule();
        rules.setId(1L);
        rules.setPointsOnCompleted(20);
        rules.setPointsOnFeedback(5);
        rules.setPointsOnReferral(25);
        rules.setRedemptionCostPoints(50);
        rules.setRedemptionRewardLabel("Voucher");
        when(loyaltyRuleRepository.findById(1L)).thenReturn(Optional.of(rules));

        // Cancelled must earn 0 points
        appt.setStatus(AppointmentStatus.CANCELLED);
        loyaltyService.awardForCompletedAppointment(appt);
        assertEquals(0, customer.getLoyaltyPointsBalance());

        // Completed earns +20 points and prevents duplicate allocation
        appt.setStatus(AppointmentStatus.COMPLETED);
        when(loyaltyTransactionRepository.existsByReferenceKey("APPT_COMPLETED_300")).thenReturn(false);
        loyaltyService.awardForCompletedAppointment(appt);
        assertEquals(20, customer.getLoyaltyPointsBalance());

        when(loyaltyTransactionRepository.existsByReferenceKey("APPT_COMPLETED_300")).thenReturn(true);
        loyaltyService.awardForCompletedAppointment(appt);
        assertEquals(20, customer.getLoyaltyPointsBalance());

        // Redemption check
        customer.setLoyaltyPointsBalance(60);
        customer.setReferralCode("T9REF101");
        when(userRepository.findById(101L)).thenReturn(Optional.of(customer));
        when(loyaltyTransactionRepository.save(any(LoyaltyTransaction.class))).thenAnswer(inv -> inv.getArgument(0));
        when(loyaltyTransactionRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of());

        LoyaltyOverviewDto afterRedeem = loyaltyService.redeemReward(101L);
        assertEquals(10, afterRedeem.getPointsBalance());
        assertEquals(10, customer.getLoyaltyPointsBalance());
    }

    @Test
    void calendarSyncService_buildsGoogleOutlookAndCancelAwareIcs() {
        CalendarSyncService syncService = new CalendarSyncService("");

        AppointmentResponseDto dto = new AppointmentResponseDto();
        dto.setId(300L);
        dto.setBookingReference("T9-20261216-PAY");
        dto.setTokenCode("A004");
        dto.setProviderName("Dr. Priya Nair");
        dto.setSpecialization("Cardiology");
        dto.setBranchName("Downtown Medical Branch");
        dto.setBranchAddress("12 MG Road, Bengaluru");
        dto.setSlotDate(LocalDate.of(2026, 12, 16));
        dto.setStartTime(LocalTime.of(10, 0));
        dto.setEndTime(LocalTime.of(10, 30));
        dto.setStatus(AppointmentStatus.BOOKED);

        CalendarLinksDto links = syncService.buildCalendarLinks(dto);
        assertTrue(links.getGoogleCalendarUrl().contains("calendar.google.com/calendar/render"));
        assertTrue(links.getOutlookWebUrl().contains("outlook.live.com"));
        assertTrue(links.getOffice365Url().contains("outlook.office.com"));
        assertFalse(links.isOauthConfigured());

        String confirmedIcs = syncService.buildIcsContent(dto);
        assertTrue(confirmedIcs.contains("STATUS:CONFIRMED"));
        assertTrue(confirmedIcs.contains("UID:appt-300@queueflow.app"));

        dto.setStatus(AppointmentStatus.CANCELLED);
        String cancelledIcs = syncService.buildIcsContent(dto);
        assertTrue(cancelledIcs.contains("STATUS:CANCELLED"));
        assertTrue(cancelledIcs.contains("METHOD:CANCEL"));
    }
}
