package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.admin.CustomerRiskDto;
import com.team9.appointment.dto.queue.QueueEntryDto;
import com.team9.appointment.dto.review.CreateReviewRequest;
import com.team9.appointment.dto.review.ReviewResponseDto;
import com.team9.appointment.dto.slot.SlotRecommendationDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.PlatformPolicy;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderReview;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.entity.enums.QueuePriority;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.PlatformPolicyRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class Phase2FeaturesTest {

    @Mock private ProviderReviewRepository reviewRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private PlatformPolicyRepository policyRepository;
    @Mock private ProviderRepository providerRepository;
    @Mock private ProviderHolidayRepository holidayRepository;
    @Mock private ProviderLeaveRepository leaveRepository;
    @Mock private TimeSlotRepository timeSlotRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private NotificationService notificationService;
    @Mock private WaitlistService waitlistService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private QueueRealtimeService queueRealtimeService;
    @Mock private AuditLogService auditLogService;

    private User customer1;
    private User customer2;
    private Provider provider1;
    private Provider provider2;
    private TimeSlot slotTomorrow10;
    private TimeSlot slotTomorrow11;

    @BeforeEach
    void setUp() {
        User provUser1 = new User();
        provUser1.setId(10L);
        provUser1.setFullName("Dr. Sharma");
        provUser1.setEmail("sharma@team9.com");
        provUser1.setRole(Role.PROVIDER);

        provider1 = new Provider();
        provider1.setId(5L);
        provider1.setUser(provUser1);
        provider1.setSpecialization("Cardiology");
        provider1.setDepartmentOrCategory("Cardiology");
        provider1.setIsAvailable(true);
        provider1.setAvgServiceMinutes(15);

        User provUser2 = new User();
        provUser2.setId(11L);
        provUser2.setFullName("Dr. Patel");
        provUser2.setEmail("patel@team9.com");
        provUser2.setRole(Role.PROVIDER);

        provider2 = new Provider();
        provider2.setId(6L);
        provider2.setUser(provUser2);
        provider2.setSpecialization("Cardiology");
        provider2.setDepartmentOrCategory("Cardiology");
        provider2.setIsAvailable(true);
        provider2.setAvgServiceMinutes(20);

        customer1 = new User();
        customer1.setId(101L);
        customer1.setFullName("Alice Rao");
        customer1.setEmail("alice@test.com");
        customer1.setRole(Role.CUSTOMER);

        customer2 = new User();
        customer2.setId(102L);
        customer2.setFullName("Bob Nair");
        customer2.setEmail("bob@test.com");
        customer2.setRole(Role.CUSTOMER);

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        slotTomorrow10 = new TimeSlot();
        slotTomorrow10.setId(50L);
        slotTomorrow10.setProvider(provider1);
        slotTomorrow10.setSlotDate(tomorrow);
        slotTomorrow10.setStartTime(LocalTime.of(10, 0));
        slotTomorrow10.setEndTime(LocalTime.of(10, 30));
        slotTomorrow10.setMaxCapacity(2);
        slotTomorrow10.setBookedCount(0);
        slotTomorrow10.setStatus(SlotStatus.AVAILABLE);

        slotTomorrow11 = new TimeSlot();
        slotTomorrow11.setId(51L);
        slotTomorrow11.setProvider(provider2);
        slotTomorrow11.setSlotDate(tomorrow);
        slotTomorrow11.setStartTime(LocalTime.of(11, 0));
        slotTomorrow11.setEndTime(LocalTime.of(11, 30));
        slotTomorrow11.setMaxCapacity(2);
        slotTomorrow11.setBookedCount(0);
        slotTomorrow11.setStatus(SlotStatus.AVAILABLE);
    }

    @Test
    void reviewService_enforcesCompletedAndAllowsAdminModeration() {
        ReviewService reviewService = new ReviewService(reviewRepository, appointmentRepository);
        reviewService.setAuditLogService(auditLogService);

        Appointment booked = new Appointment();
        booked.setId(1L);
        booked.setBookingReference("T9-BOOKED");
        booked.setCustomer(customer1);
        booked.setProvider(provider1);
        booked.setStatus(AppointmentStatus.BOOKED);

        CreateReviewRequest req = new CreateReviewRequest();
        req.setAppointmentId(1L);
        req.setRating(5);
        req.setComment("Great doctor");

        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(booked));
        assertThrows(BadRequestException.class, () -> reviewService.createReview(101L, req));

        ProviderReview existing = new ProviderReview();
        existing.setId(9L);
        existing.setAppointment(booked);
        existing.setCustomer(customer1);
        existing.setProvider(provider1);
        existing.setRating(2);
        existing.setComment("Inappropriate");
        existing.setVisible(true);

        CustomUserDetails admin = mock(CustomUserDetails.class);
        when(reviewRepository.findById(9L)).thenReturn(Optional.of(existing));
        when(reviewRepository.save(any(ProviderReview.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewResponseDto moderated = reviewService.moderateReview(9L, false, "Hidden for policy", admin);
        assertFalse(moderated.getVisible());
        assertEquals("Hidden for policy", moderated.getModerationNote());
        verify(auditLogService).log(eq(admin), eq("REVIEW_MODERATED"), eq("REVIEW"), eq(9L), eq("T9-BOOKED"), any());
    }

    @Test
    void noShowService_calculatesRiskScoreAndEnforcesConfiguredCapOnly() {
        NoShowService noShowService = new NoShowService(
                userRepository, appointmentRepository, policyRepository, auditLogService);

        Appointment ns1 = new Appointment();
        ns1.setStatus(AppointmentStatus.NO_SHOW);
        Appointment ns2 = new Appointment();
        ns2.setStatus(AppointmentStatus.NO_SHOW);
        Appointment ns3 = new Appointment();
        ns3.setStatus(AppointmentStatus.NO_SHOW);
        Appointment active = new Appointment();
        active.setStatus(AppointmentStatus.BOOKED);

        CustomerRiskDto risk = noShowService.calculateCustomerRisk(customer1, List.of(ns1, ns2, ns3, active));
        assertEquals("HIGH", risk.getRiskLevel());
        assertTrue(risk.getRiskScore() >= 60);
        assertEquals(3, risk.getNoShowCount());
        assertFalse(risk.getRiskFactors().isEmpty());

        PlatformPolicy policy = new PlatformPolicy();
        policy.setId(1L);
        policy.setNoShowRestrictionThreshold(3);
        policy.setMaxActiveBookingsWhenRestricted(1);
        policy.setEnforceActiveBookingCap(true);

        when(policyRepository.findById(1L)).thenReturn(Optional.of(policy));
        when(appointmentRepository.findByCustomerIdWithDetails(customer1.getId(), null))
                .thenReturn(List.of(ns1, ns2, ns3, active));

        // Repeated confirmed NO_SHOW (3 >= threshold 3) + 1 active booking (>= max 1) throws ConflictException
        assertThrows(ConflictException.class, () -> noShowService.validateBookingAllowed(customer1));

        // Risk score prediction alone (when enforceActiveBookingCap = false and not restricted) must NOT reject
        policy.setEnforceActiveBookingCap(false);
        noShowService.validateBookingAllowed(customer1);
    }

    @Test
    void queueService_ordersEmergencyAheadOfNormalAndLogsChanges() {
        QueueService queueService = new QueueService(
                appointmentRepository, providerRepository, timeSlotRepository, userRepository,
                passwordEncoder, notificationService, waitlistService, eventPublisher,
                queueRealtimeService, reviewRepository, auditLogService);

        Appointment serving = new Appointment();
        serving.setId(1L);
        serving.setBookingReference("T9-01");
        serving.setCustomer(customer1);
        serving.setProvider(provider1);
        serving.setTimeSlot(slotTomorrow10);
        serving.setTokenNumber(1);
        serving.setStatus(AppointmentStatus.SERVING);
        serving.setQueuePriority(QueuePriority.NORMAL);

        Appointment normalWaiting = new Appointment();
        normalWaiting.setId(2L);
        normalWaiting.setBookingReference("T9-02");
        normalWaiting.setCustomer(customer1);
        normalWaiting.setProvider(provider1);
        normalWaiting.setTimeSlot(slotTomorrow10);
        normalWaiting.setTokenNumber(2);
        normalWaiting.setStatus(AppointmentStatus.CHECKED_IN);
        normalWaiting.setQueuePriority(QueuePriority.NORMAL);

        Appointment emergencyWaiting = new Appointment();
        emergencyWaiting.setId(3L);
        emergencyWaiting.setBookingReference("T9-03");
        emergencyWaiting.setCustomer(customer2);
        emergencyWaiting.setProvider(provider1);
        emergencyWaiting.setTimeSlot(slotTomorrow11);
        emergencyWaiting.setTokenNumber(3);
        emergencyWaiting.setStatus(AppointmentStatus.CHECKED_IN);
        emergencyWaiting.setQueuePriority(QueuePriority.NORMAL);

        when(appointmentRepository.findByIdWithDetails(3L)).thenReturn(Optional.of(emergencyWaiting));
        when(appointmentRepository.findByProviderAndDateAndStatusIn(
                provider1.getId(), slotTomorrow11.getSlotDate(), QueueService.ACTIVE_QUEUE_STATUSES))
                .thenReturn(List.of(serving, normalWaiting, emergencyWaiting));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(appointmentRepository.findRecentCompletedWithDurationByProvider(eq(provider1.getId()), any(PageRequest.class)))
                .thenReturn(List.of());

        CustomUserDetails providerActor = mock(CustomUserDetails.class);
        when(providerActor.getRole()).thenReturn(Role.PROVIDER);
        when(providerActor.getId()).thenReturn(10L);

        QueueEntryDto updated = queueService.updateAppointmentPriority(
                3L, QueuePriority.EMERGENCY, "Chest pain triage", providerActor);

        assertEquals(QueuePriority.EMERGENCY, updated.getQueuePriority());
        assertEquals(2, updated.getQueuePosition()); // Serving stays #1, emergency moves right behind at #2!
        verify(notificationService).sendNotification(
                eq(customer2), any(), any(), eq(NotificationType.QUEUE_UPDATE), eq(3L));
        verify(notificationService).sendNotification(
                eq(customer1), any(), any(), eq(NotificationType.QUEUE_UPDATE), eq(2L));
        verify(auditLogService).log(
                eq(providerActor), eq("QUEUE_PRIORITY_UPDATED"), eq("APPOINTMENT"), eq(3L), eq("T9-03"), any());
    }

    @Test
    void recommendationService_suggestsAlternativeProviderWhenPreferredHasNoSlots() {
        RecommendationService recommendationService = new RecommendationService(
                providerRepository, timeSlotRepository, holidayRepository, leaveRepository, reviewRepository);

        LocalDate target = slotTomorrow10.getSlotDate();
        when(providerRepository.findByIdWithUser(provider1.getId())).thenReturn(Optional.of(provider1));
        when(providerRepository.searchProviders(null, "Cardiology", true))
                .thenReturn(List.of(provider1, provider2));

        // Preferred provider1 has NO open slots, alternative provider2 DOES
        when(timeSlotRepository.findByProviderIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
                eq(provider1.getId()), any(), any())).thenReturn(List.of());
        when(timeSlotRepository.findByProviderIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
                eq(provider2.getId()), any(), any())).thenReturn(List.of(slotTomorrow11));

        when(holidayRepository.findByProviderIdOrderByHolidayDateAsc(provider2.getId())).thenReturn(List.of());
        when(leaveRepository.findOverlappingLeaves(eq(provider2.getId()), any(), any())).thenReturn(List.of());
        when(reviewRepository.findAverageRatingByProviderId(provider2.getId())).thenReturn(4.8);
        when(reviewRepository.countByProviderId(provider2.getId())).thenReturn(12L);

        List<SlotRecommendationDto> recs = recommendationService.getRecommendations(
                target, LocalTime.of(11, 0), "Cardiology", provider1.getId(), 5);

        assertEquals(1, recs.size());
        assertEquals(provider2.getId(), recs.get(0).getProviderId());
        assertTrue(recs.get(0).isAlternativeProvider());
        assertEquals("LOW_TRAFFIC", recs.get(0).getCrowdLevel());
        assertTrue(recs.get(0).getTags().contains("Alternative Specialist"));
    }
}
