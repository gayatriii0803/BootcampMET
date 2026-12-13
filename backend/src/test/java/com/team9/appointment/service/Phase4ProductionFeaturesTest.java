package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.appointment.CreateAppointmentRequest;
import com.team9.appointment.dto.appointment.CreateRecurringAppointmentRequest;
import com.team9.appointment.dto.appointment.RecurringBookingResultDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.payment.ValidateCouponResponseDto;
import com.team9.appointment.dto.queue.CompleteAppointmentRequest;
import com.team9.appointment.dto.queue.KioskCheckInRequest;
import com.team9.appointment.dto.queue.KioskCheckInResponseDto;
import com.team9.appointment.dto.queue.ProviderQueueOverviewDto;
import com.team9.appointment.dto.queue.QueueEntryDto;
import com.team9.appointment.dto.queue.QueuePauseRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.PlatformPolicy;
import com.team9.appointment.entity.PromoCoupon;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderServiceOffering;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.PaymentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.PlatformPolicyRepository;
import com.team9.appointment.repository.PromoCouponRepository;
import com.team9.appointment.repository.ProviderBreakRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.ProviderServiceOfferingRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class Phase4ProductionFeaturesTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private TimeSlotRepository timeSlotRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProviderRepository providerRepository;
    @Mock private NotificationService notificationService;
    @Mock private WaitlistService waitlistService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private ProviderReviewRepository reviewRepository;
    @Mock private ProviderHolidayRepository holidayRepository;
    @Mock private ProviderBreakRepository breakRepository;
    @Mock private ProviderLeaveRepository leaveRepository;
    @Mock private QueueRealtimeService queueRealtimeService;
    @Mock private AuditLogService auditLogService;
    @Mock private ProviderServiceOfferingRepository offeringRepository;
    @Mock private PromoCouponRepository couponRepository;
    @Mock private PlatformPolicyRepository policyRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AppointmentService buildAppointmentService() {
        AppointmentService svc = new AppointmentService(
                appointmentRepository, timeSlotRepository, userRepository, providerRepository,
                notificationService, waitlistService, eventPublisher, reviewRepository,
                holidayRepository, breakRepository, leaveRepository, queueRealtimeService, auditLogService
        );
        svc.setProductionHelpers(offeringRepository, couponRepository, policyRepository);
        return svc;
    }

    private QueueService buildQueueService() {
        return new QueueService(
                appointmentRepository, providerRepository, timeSlotRepository, userRepository,
                passwordEncoder, notificationService, waitlistService, eventPublisher,
                queueRealtimeService, reviewRepository, auditLogService
        );
    }

    private Provider sampleProvider() {
        User provUser = new User();
        provUser.setId(20L);
        provUser.setFullName("Dr. Priya Nair");
        provUser.setEmail("provider@example.com");
        provUser.setRole(Role.PROVIDER);
        provUser.setIsActive(true);

        Provider p = new Provider();
        p.setId(5L);
        p.setUser(provUser);
        p.setSpecialization("Cardiology");
        p.setDepartmentOrCategory("Medical");
        p.setIsAvailable(true);
        p.setAvgServiceMinutes(20);
        p.setConsultationFee(new BigDecimal("600.00"));
        p.setWorkingDays("MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY");
        p.setWorkStartTime(LocalTime.of(8, 0));
        p.setWorkEndTime(LocalTime.of(20, 0));
        return p;
    }

    private User sampleCustomer() {
        User c = new User();
        c.setId(10L);
        c.setFullName("Aarav Mehta");
        c.setEmail("aarav@gmail.com");
        c.setPhone("9876543210");
        c.setRole(Role.CUSTOMER);
        c.setIsActive(true);
        return c;
    }

    @Test
    void serviceOfferingAndPromoCouponApplyToBookingAndRecurringSkipsMissingDates() {
        AppointmentService service = buildAppointmentService();
        Provider provider = sampleProvider();
        User customer = sampleCustomer();

        LocalDate day1 = LocalDate.now().plusDays(1);
        LocalDate day2 = day1.plusWeeks(1);
        LocalDate day3 = day1.plusWeeks(2);

        TimeSlot slot1 = new TimeSlot();
        slot1.setId(101L);
        slot1.setProvider(provider);
        slot1.setSlotDate(day1);
        slot1.setStartTime(LocalTime.of(10, 0));
        slot1.setEndTime(LocalTime.of(10, 30));
        slot1.setMaxCapacity(2);
        slot1.setBookedCount(0);
        slot1.setStatus(SlotStatus.AVAILABLE);

        TimeSlot slot2 = new TimeSlot();
        slot2.setId(102L);
        slot2.setProvider(provider);
        slot2.setSlotDate(day2);
        slot2.setStartTime(LocalTime.of(10, 0));
        slot2.setEndTime(LocalTime.of(10, 30));
        slot2.setMaxCapacity(2);
        slot2.setBookedCount(0);
        slot2.setStatus(SlotStatus.AVAILABLE);

        ProviderServiceOffering offering = new ProviderServiceOffering();
        offering.setId(77L);
        offering.setProvider(provider);
        offering.setName("Comprehensive Echo Consultation");
        offering.setDurationMinutes(40);
        offering.setPrice(new BigDecimal("1000.00"));
        offering.setIsActive(true);

        PromoCoupon coupon = new PromoCoupon();
        coupon.setId(3L);
        coupon.setCode("SAVE20");
        coupon.setDiscountPercent(20);
        coupon.setMaxDiscountAmount(new BigDecimal("150.00"));
        coupon.setValidUntil(LocalDate.now().plusDays(30));
        coupon.setUsageLimit(50);
        coupon.setUsedCount(0);
        coupon.setIsActive(true);

        when(timeSlotRepository.findByIdWithProvider(101L)).thenReturn(Optional.of(slot1));
        when(timeSlotRepository.findByProviderIdAndSlotDateOrderByStartTimeAsc(5L, day1)).thenReturn(List.of(slot1));
        when(timeSlotRepository.findByProviderIdAndSlotDateOrderByStartTimeAsc(5L, day2)).thenReturn(List.of(slot2));
        when(timeSlotRepository.findByProviderIdAndSlotDateOrderByStartTimeAsc(5L, day3)).thenReturn(List.of());
        when(timeSlotRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(slot1));
        when(timeSlotRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(slot2));
        when(userRepository.findById(10L)).thenReturn(Optional.of(customer));
        when(offeringRepository.findById(77L)).thenReturn(Optional.of(offering));
        when(couponRepository.findByCodeIgnoreCase(any())).thenReturn(Optional.of(coupon));
        when(timeSlotRepository.save(any(TimeSlot.class))).thenAnswer(inv -> inv.getArgument(0));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            if (a.getId() == null) a.setId(500L);
            return a;
        });

        CreateRecurringAppointmentRequest req = new CreateRecurringAppointmentRequest();
        req.setTimeSlotId(101L);
        req.setRecurrenceType("WEEKLY");
        req.setOccurrences(3);
        req.setServiceOfferingId(77L);
        req.setPromoCode("save20");
        req.setIntakeNotes("Chest tightness on stairs");

        RecurringBookingResultDto res = service.bookRecurringSeries(10L, req);

        assertEquals(3, res.getRequestedCount());
        assertEquals(2, res.getBookedCount());
        assertEquals(List.of(day3), res.getSkippedDates());
        AppointmentResponseDto first = res.getBookedAppointments().get(0);
        assertEquals("Comprehensive Echo Consultation", first.getServiceName());
        assertEquals("SAVE20", first.getPromoCode());
        assertEquals(new BigDecimal("150.00"), first.getDiscountAmount());
        assertEquals(new BigDecimal("850.00"), first.getQuotedFee());
        assertEquals("Chest tightness on stairs", first.getIntakeNotes());
    }

    @Test
    void promoCouponValidationRejectsExpiredCoupon() {
        PromoCoupon expired = new PromoCoupon();
        expired.setCode("OLD10");
        expired.setDiscountPercent(10);
        expired.setValidUntil(LocalDate.now().minusDays(1));
        expired.setIsActive(true);

        when(couponRepository.findByCodeIgnoreCase("OLD10")).thenReturn(Optional.of(expired));
        PromoCouponService couponService = new PromoCouponService(couponRepository, auditLogService);

        assertThrows(ConflictException.class, () -> couponService.validateCoupon("OLD10", new BigDecimal("500.00")));
    }

    @Test
    void cancellationComputesRefundFromPolicyHoursThreshold() {
        AppointmentService service = buildAppointmentService();
        Provider provider = sampleProvider();
        User customer = sampleCustomer();

        TimeSlot earlySlot = new TimeSlot();
        earlySlot.setId(8L);
        earlySlot.setProvider(provider);
        earlySlot.setSlotDate(LocalDate.now().plusDays(2));
        earlySlot.setStartTime(LocalTime.of(14, 0));
        earlySlot.setEndTime(LocalTime.of(14, 30));
        earlySlot.setMaxCapacity(2);
        earlySlot.setBookedCount(1);
        earlySlot.setStatus(SlotStatus.AVAILABLE);

        Appointment paidAppt = new Appointment();
        paidAppt.setId(91L);
        paidAppt.setBookingReference("T9-REFUND-1");
        paidAppt.setCustomer(customer);
        paidAppt.setProvider(provider);
        paidAppt.setTimeSlot(earlySlot);
        paidAppt.setTokenNumber(3);
        paidAppt.setStatus(AppointmentStatus.BOOKED);
        paidAppt.setPaymentStatus(PaymentStatus.SUCCESS);
        paidAppt.setPaidAmount(new BigDecimal("500.00"));

        PlatformPolicy policy = new PlatformPolicy();
        policy.setFullRefundHoursThreshold(24);
        policy.setLateRefundPercent(50);

        when(appointmentRepository.findByIdWithDetails(91L)).thenReturn(Optional.of(paidAppt));
        when(policyRepository.findById(PlatformPolicy.DEFAULT_ID)).thenReturn(Optional.of(policy));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(timeSlotRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(earlySlot));
        when(timeSlotRepository.save(any(TimeSlot.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDto cancelled = service.cancelAppointment(91L, new CustomUserDetails(customer));

        assertEquals(AppointmentStatus.CANCELLED, cancelled.getStatus());
        assertEquals(100, cancelled.getRefundPercent());
        assertEquals(new BigDecimal("500.00"), cancelled.getRefundAmount());
        assertNotNull(cancelled.getRefundNote());
    }

    @Test
    void kioskCheckInQueuePauseAndPostVisitCompletionNotesWorkEndToEnd() {
        QueueService queueService = buildQueueService();
        Provider provider = sampleProvider();
        User customer = sampleCustomer();

        TimeSlot todaySlot = new TimeSlot();
        todaySlot.setId(22L);
        todaySlot.setProvider(provider);
        todaySlot.setSlotDate(LocalDate.now());
        todaySlot.setStartTime(LocalTime.of(11, 0));
        todaySlot.setEndTime(LocalTime.of(11, 30));

        Appointment appt = new Appointment();
        appt.setId(300L);
        appt.setBookingReference("T9-KIOSK-01");
        appt.setQrToken("secure-kiosk-qr");
        appt.setCustomer(customer);
        appt.setProvider(provider);
        appt.setTimeSlot(todaySlot);
        appt.setTokenNumber(4);
        appt.setStatus(AppointmentStatus.BOOKED);

        when(appointmentRepository.findByBookingReferenceWithDetails("T9-KIOSK-01")).thenReturn(Optional.of(appt));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(appointmentRepository.findByProviderAndDateAndStatusIn(eq(5L), eq(LocalDate.now()), anyList()))
                .thenReturn(List.of(appt));

        KioskCheckInRequest kioskReq = new KioskCheckInRequest();
        kioskReq.setBookingReference("T9-KIOSK-01");
        KioskCheckInResponseDto kioskRes = queueService.kioskCheckIn(kioskReq);

        assertEquals("A004", kioskRes.getTokenCode());
        assertEquals(AppointmentStatus.CHECKED_IN, kioskRes.getStatus());
        assertEquals("Aarav M.", kioskRes.getCustomerDisplayName());

        when(providerRepository.findByUserIdWithUser(20L)).thenReturn(Optional.of(provider));
        when(providerRepository.save(any(Provider.class))).thenAnswer(inv -> inv.getArgument(0));

        QueuePauseRequest pauseReq = new QueuePauseRequest();
        pauseReq.setPaused(true);
        pauseReq.setMessage("Urgent ER case - back in 10 mins");
        ProviderQueueOverviewDto pausedOverview = queueService.pauseProviderQueue(20L, pauseReq, new CustomUserDetails(provider.getUser()));

        assertTrue(pausedOverview.getQueuePaused());
        assertEquals("Urgent ER case - back in 10 mins", pausedOverview.getQueuePauseMessage());
        verify(queueRealtimeService).publishQueueChanged(5L, LocalDate.now(), "QUEUE_PAUSE_UPDATED");

        when(appointmentRepository.findByIdWithDetails(300L)).thenReturn(Optional.of(appt));
        CompleteAppointmentRequest completeReq = new CompleteAppointmentRequest();
        completeReq.setCompletionNotes("Normal ECG. Continue medication.");
        completeReq.setFollowUpSuggestedDays(14);

        QueueEntryDto completed = queueService.completeAppointment(300L, completeReq, new CustomUserDetails(provider.getUser()));
        assertEquals(AppointmentStatus.COMPLETED, completed.getStatus());
        assertEquals("Normal ECG. Continue medication.", completed.getCompletionNotes());
        assertEquals(14, completed.getFollowUpSuggestedDays());
    }

    @Test
    void smsListenerRespectsUserChannelOptOuts() {
        SmsNotificationService sms = mock(SmsNotificationService.class);
        EmailNotificationService email = mock(EmailNotificationService.class);
        AppointmentSmsListener listener = new AppointmentSmsListener(sms, email);
        listener.setAppointmentRepository(appointmentRepository);

        User optedOutCustomer = sampleCustomer();
        optedOutCustomer.setSmsNotificationsEnabled(false);
        optedOutCustomer.setEmailNotificationsEnabled(true);

        Appointment appt = new Appointment();
        appt.setId(401L);
        appt.setCustomer(optedOutCustomer);
        when(appointmentRepository.findByIdWithDetails(401L)).thenReturn(Optional.of(appt));

        AppointmentSmsEvent event = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                401L, "T9-OPT-1", "Aarav Mehta", "9876543210", "Dr. Priya",
                LocalDate.now(), LocalTime.of(10, 0), "aarav@gmail.com", 1
        );
        listener.onAppointmentSmsEvent(event);

        verify(sms, never()).sendAppointmentSms(any());
        verify(email).sendAppointmentEmail(event);
    }
}
