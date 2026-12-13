package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team9.appointment.dto.chatbot.ChatbotConfirmRequest;
import com.team9.appointment.dto.payment.PaymentVerifyRequest;
import com.team9.appointment.dto.queue.QrCheckInRequest;
import com.team9.appointment.dto.queue.QrCheckInResponseDto;
import com.team9.appointment.dto.review.CreateReviewRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.PaymentTransaction;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.WaitingList;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.PaymentStatus;
import com.team9.appointment.entity.enums.QueuePriority;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.WaitingListStatus;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.PaymentTransactionRepository;
import com.team9.appointment.repository.ProviderBreakRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.repository.WaitingListRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class Phase5SecurityAndIntegrationTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private TimeSlotRepository timeSlotRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProviderRepository providerRepository;
    @Mock private NotificationService notificationService;
    @Mock private WaitlistService waitlistServiceMock;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private ProviderReviewRepository reviewRepository;
    @Mock private ProviderHolidayRepository holidayRepository;
    @Mock private ProviderBreakRepository breakRepository;
    @Mock private ProviderLeaveRepository leaveRepository;
    @Mock private QueueRealtimeService queueRealtimeService;
    @Mock private AuditLogService auditLogService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private WaitingListRepository waitingListRepository;
    @Mock private PaymentTransactionRepository paymentRepository;
    @Mock private ProviderService providerService;
    @Mock private RecommendationService recommendationService;

    private AppointmentService appointmentService;
    private QueueService queueService;
    private ReviewService reviewService;
    private WaitlistService waitlistService;
    private PaymentService paymentService;
    private ChatbotService chatbotService;

    private User customerOwner;
    private User otherCustomer;
    private User providerUser;
    private User otherProviderUser;
    private Provider provider;
    private TimeSlot todaySlot;
    private Appointment appt;

    @BeforeEach
    void setUp() {
        appointmentService = new AppointmentService(
                appointmentRepository, timeSlotRepository, userRepository, providerRepository,
                notificationService, waitlistServiceMock, eventPublisher, reviewRepository,
                holidayRepository, breakRepository, leaveRepository, queueRealtimeService, auditLogService
        );
        queueService = new QueueService(
                appointmentRepository, providerRepository, timeSlotRepository, userRepository,
                passwordEncoder, notificationService, waitlistServiceMock, eventPublisher,
                queueRealtimeService, reviewRepository, auditLogService
        );
        reviewService = new ReviewService(reviewRepository, appointmentRepository);
        waitlistService = new WaitlistService(
                waitingListRepository, providerRepository, timeSlotRepository, userRepository,
                appointmentRepository, notificationService, eventPublisher, queueRealtimeService, auditLogService
        );
        paymentService = new PaymentService(
                "rzp_test_key", "rzp_test_secret", paymentRepository, appointmentRepository, auditLogService,
                eventPublisher, mock(HttpClient.class), new ObjectMapper()
        );
        chatbotService = new ChatbotService(
                providerService, recommendationService, appointmentService, queueService, auditLogService
        );

        customerOwner = makeUser(10L, "Aarav Customer", "aarav@test.com", Role.CUSTOMER);
        otherCustomer = makeUser(11L, "Rohan Intruder", "rohan@test.com", Role.CUSTOMER);
        providerUser = makeUser(20L, "Dr. Priya Sharma", "priya@test.com", Role.PROVIDER);
        otherProviderUser = makeUser(21L, "Dr. Other", "other@test.com", Role.PROVIDER);

        provider = new Provider();
        provider.setId(5L);
        provider.setUser(providerUser);
        provider.setSpecialization("Cardiology");
        provider.setDepartmentOrCategory("Cardiology");
        provider.setAvgServiceMinutes(15);
        provider.setConsultationFee(new BigDecimal("500.00"));
        provider.setIsAvailable(true);

        todaySlot = new TimeSlot();
        todaySlot.setId(300L);
        todaySlot.setProvider(provider);
        todaySlot.setSlotDate(LocalDate.now());
        todaySlot.setStartTime(LocalTime.of(10, 0));
        todaySlot.setEndTime(LocalTime.of(10, 30));

        appt = new Appointment();
        appt.setId(500L);
        appt.setBookingReference("T9-20261213-SAFE");
        appt.setQrToken("secure-random-qr-token-500");
        appt.setCustomer(customerOwner);
        appt.setProvider(provider);
        appt.setTimeSlot(todaySlot);
        appt.setTokenNumber(1);
        appt.setStatus(AppointmentStatus.BOOKED);
        appt.setQueuePriority(QueuePriority.NORMAL);
    }

    private User makeUser(Long id, String name, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setFullName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setIsActive(true);
        return u;
    }

    @Test
    void blocksCrossCustomerAppointmentAccessAndCancel() {
        when(appointmentRepository.findByIdWithDetails(500L)).thenReturn(Optional.of(appt));

        assertThrows(AccessDeniedException.class,
                () -> appointmentService.getAppointmentById(500L, new CustomUserDetails(otherCustomer)));
        assertThrows(AccessDeniedException.class,
                () -> appointmentService.cancelAppointment(500L, new CustomUserDetails(otherCustomer)));
    }

    @Test
    void blocksCrossCustomerReviewAndWaitlistClaim() {
        appt.setStatus(AppointmentStatus.COMPLETED);
        when(appointmentRepository.findByIdWithDetails(500L)).thenReturn(Optional.of(appt));

        CreateReviewRequest reviewReq = new CreateReviewRequest();
        reviewReq.setAppointmentId(500L);
        reviewReq.setRating(5);
        assertThrows(AccessDeniedException.class,
                () -> reviewService.createReview(otherCustomer.getId(), reviewReq));

        WaitingList entry = new WaitingList();
        entry.setId(77L);
        entry.setCustomer(customerOwner);
        entry.setProvider(provider);
        entry.setStatus(WaitingListStatus.NOTIFIED);
        entry.setOfferExpiresAt(LocalDateTime.now().plusMinutes(10));
        when(waitingListRepository.findByIdWithDetails(77L)).thenReturn(Optional.of(entry));

        assertThrows(AccessDeniedException.class,
                () -> waitlistService.acceptWaitlistOffer(77L, otherCustomer.getId()));
    }

    @Test
    void blocksUnauthorizedRolesAndCrossProviderQueueControl() {
        when(appointmentRepository.findByIdWithDetails(500L)).thenReturn(Optional.of(appt));

        // Customer cannot escalate queue priority
        assertThrows(AccessDeniedException.class, () -> queueService.updateAppointmentPriority(
                500L, QueuePriority.EMERGENCY, "Self escalate", new CustomUserDetails(customerOwner)
        ));

        // Unrelated provider cannot escalate priority or scan QR pass
        assertThrows(AccessDeniedException.class, () -> queueService.updateAppointmentPriority(
                500L, QueuePriority.EMERGENCY, "Cross provider", new CustomUserDetails(otherProviderUser)
        ));

        when(appointmentRepository.findByQrTokenWithDetails("secure-random-qr-token-500"))
                .thenReturn(Optional.of(appt));
        QrCheckInRequest qrReq = new QrCheckInRequest();
        qrReq.setQrPayload("T9QR:secure-random-qr-token-500");

        assertThrows(AccessDeniedException.class,
                () -> queueService.checkInByQr(qrReq, new CustomUserDetails(otherProviderUser)));
    }

    @Test
    void rejectsInvalidCancelledAndDuplicateQrCheckInsAndAcceptsValidScan() {
        // 1. Rejects malformed JSON / PII-like QR payload
        QrCheckInRequest badJson = new QrCheckInRequest();
        badJson.setQrPayload("{\"email\":\"victim@test.com\"}");
        assertThrows(BadRequestException.class,
                () -> queueService.checkInByQr(badJson, new CustomUserDetails(providerUser)));

        // 2. Rejects cancelled appointment QR check-in
        appt.setStatus(AppointmentStatus.CANCELLED);
        when(appointmentRepository.findByQrTokenWithDetails("secure-random-qr-token-500"))
                .thenReturn(Optional.of(appt));
        QrCheckInRequest validPayload = new QrCheckInRequest();
        validPayload.setQrPayload("T9QR:secure-random-qr-token-500");
        assertThrows(ConflictException.class,
                () -> queueService.checkInByQr(validPayload, new CustomUserDetails(providerUser)));

        // 3. Accepts valid BOOKED appointment QR check-in once
        appt.setStatus(AppointmentStatus.BOOKED);
        when(appointmentRepository.findByProviderAndDateAndStatusIn(any(), any(), any()))
                .thenReturn(List.of(appt));
        when(appointmentRepository.findRecentCompletedWithDurationByProvider(any(), any()))
                .thenReturn(Collections.emptyList());
        when(appointmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        QrCheckInResponseDto res = queueService.checkInByQr(validPayload, new CustomUserDetails(providerUser));
        assertTrue(res.getStatusMessage().contains("Check-in Successful"));
        assertEquals(AppointmentStatus.CHECKED_IN, res.getQueueEntry().getStatus());

        // 4. Rejects duplicate QR check-in
        assertThrows(ConflictException.class,
                () -> queueService.checkInByQr(validPayload, new CustomUserDetails(providerUser)));
    }

    @Test
    void enforcesPaymentVerificationOwnershipAndRefundAuthorization() {
        PaymentTransaction tx = new PaymentTransaction();
        tx.setId(80L);
        tx.setAppointment(appt);
        tx.setCustomer(customerOwner);
        tx.setRazorpayOrderId("order_123");
        tx.setAmount(new BigDecimal("500.00"));
        tx.setCurrency("INR");
        tx.setStatus(PaymentStatus.PENDING);

        PaymentVerifyRequest verifyReq = new PaymentVerifyRequest();
        verifyReq.setAppointmentId(500L);
        verifyReq.setRazorpayOrderId("order_123");
        verifyReq.setRazorpayPaymentId("pay_123");
        verifyReq.setRazorpaySignature("tampered_sig");

        when(paymentRepository.findByRazorpayOrderId("order_123")).thenReturn(Optional.of(tx));
        assertThrows(AccessDeniedException.class,
                () -> paymentService.verifyPayment(verifyReq, otherCustomer.getId()));

        // Owner with tampered HMAC signature is rejected and transaction is marked FAILED
        assertThrows(BadRequestException.class,
                () -> paymentService.verifyPayment(verifyReq, customerOwner.getId()));
        assertEquals(PaymentStatus.FAILED, tx.getStatus());

        assertThrows(AccessDeniedException.class,
                () -> paymentService.refundTransaction(80L, "Unauthorized", new CustomUserDetails(customerOwner)));
    }

    @Test
    void enforcesChatbotConfirmationOwnershipAndRoleBounds() {
        ChatbotConfirmRequest bookReq = new ChatbotConfirmRequest();
        bookReq.setActionType("BOOK");
        bookReq.setSlotId(300L);

        // Provider cannot book customer appointments via assistant
        assertThrows(BadRequestException.class,
                () -> chatbotService.executeConfirmedAction(bookReq, new CustomUserDetails(providerUser)));

        // Intruder cannot cancel another user's appointment via assistant
        when(appointmentRepository.findByIdWithDetails(500L)).thenReturn(Optional.of(appt));
        ChatbotConfirmRequest cancelReq = new ChatbotConfirmRequest();
        cancelReq.setActionType("CANCEL");
        cancelReq.setAppointmentId(500L);

        assertThrows(AccessDeniedException.class,
                () -> chatbotService.executeConfirmedAction(cancelReq, new CustomUserDetails(otherCustomer)));
    }
}
