package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.intelligence.CrowdOverviewDto;
import com.team9.appointment.dto.intelligence.ProviderCrowdInsightDto;
import com.team9.appointment.dto.queue.CustomerQueueTrackingDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.BranchRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class Phase1PredictiveIntelligenceTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private ProviderRepository providerRepository;
    @Mock private TimeSlotRepository timeSlotRepository;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private NotificationService notificationService;
    @Mock private WaitlistService waitlistService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private QueueRealtimeService queueRealtimeService;
    @Mock private ProviderReviewRepository reviewRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private BranchRepository branchRepository;

    private QueueService queueService;
    private PredictiveIntelligenceService intelligenceService;

    private Provider busyCardio;
    private Provider calmCardio;
    private Provider dermProvider;
    private User customer1;
    private Branch branch;

    @BeforeEach
    void setUp() {
        queueService = new QueueService(
                appointmentRepository, providerRepository, timeSlotRepository, userRepository,
                passwordEncoder, notificationService, waitlistService, eventPublisher,
                queueRealtimeService, reviewRepository, auditLogService
        );
        intelligenceService = new PredictiveIntelligenceService(
                providerRepository, appointmentRepository, timeSlotRepository, branchRepository, queueService
        );

        branch = new Branch();
        branch.setId(1L);
        branch.setName("Main Center");
        branch.setCity("Bengaluru");

        customer1 = makeUser(100L, "Riya Customer", Role.CUSTOMER);
        busyCardio = makeProvider(5L, "Dr. Sharma", "Cardiology", "Cardiology", 10);
        calmCardio = makeProvider(6L, "Dr. Patel", "Cardiology", "Cardiology", 20);
        dermProvider = makeProvider(7L, "Dr. Nair", "Dermatology", "Dermatology", 20);
    }

    private User makeUser(Long id, String name, Role role) {
        User u = new User();
        u.setId(id);
        u.setFullName(name);
        u.setEmail(name.toLowerCase().replace(" ", "") + "@test.com");
        u.setRole(role);
        u.setIsActive(true);
        return u;
    }

    private Provider makeProvider(Long id, String name, String spec, String dept, int maxDaily) {
        Provider p = new Provider();
        p.setId(id);
        p.setUser(makeUser(200L + id, name, Role.PROVIDER));
        p.setSpecialization(spec);
        p.setDepartmentOrCategory(dept);
        p.setAvgServiceMinutes(15);
        p.setMaxDailyAppointments(maxDaily);
        p.setWorkStartTime(LocalTime.of(9, 0));
        p.setWorkEndTime(LocalTime.of(17, 0));
        p.setBranch(branch);
        p.setIsAvailable(true);
        return p;
    }

    @Test
    void predictiveQueueTrackingComputesTimeWindowRangeAndConfidence() {
        LocalDate today = LocalDate.now();
        TimeSlot s1 = new TimeSlot();
        s1.setId(1L);
        s1.setSlotDate(today);
        s1.setStartTime(LocalTime.of(10, 0));
        s1.setEndTime(LocalTime.of(10, 15));

        TimeSlot s2 = new TimeSlot();
        s2.setId(2L);
        s2.setSlotDate(today);
        s2.setStartTime(LocalTime.of(10, 15));
        s2.setEndTime(LocalTime.of(10, 30));

        Appointment headServing = new Appointment();
        headServing.setId(11L);
        headServing.setBookingReference("T9-HEAD");
        headServing.setCustomer(customer1);
        headServing.setProvider(busyCardio);
        headServing.setTimeSlot(s1);
        headServing.setTokenNumber(1);
        headServing.setStatus(AppointmentStatus.SERVING);
        headServing.setStartedAt(LocalDateTime.now().minusMinutes(5));

        Appointment myWaiting = new Appointment();
        myWaiting.setId(12L);
        myWaiting.setBookingReference("T9-WAIT");
        myWaiting.setCustomer(customer1);
        myWaiting.setProvider(busyCardio);
        myWaiting.setTimeSlot(s2);
        myWaiting.setTokenNumber(2);
        myWaiting.setStatus(AppointmentStatus.CHECKED_IN);

        // Provide 4 historical completed visits to reach MODERATE confidence
        List<Appointment> hist = List.of(1, 2, 3, 4).stream().map(i -> {
            Appointment h = new Appointment();
            h.setStartedAt(LocalDateTime.now().minusDays(i).minusMinutes(12));
            h.setCompletedAt(LocalDateTime.now().minusDays(i));
            return h;
        }).toList();

        when(appointmentRepository.findActiveByCustomerIdWithDetails(eq(100L), any())).thenReturn(List.of(myWaiting));
        when(appointmentRepository.findByProviderAndDateAndStatusIn(eq(5L), eq(today), any()))
                .thenReturn(List.of(headServing, myWaiting));
        when(appointmentRepository.findRecentCompletedWithDurationByProvider(eq(5L), any())).thenReturn(hist);

        List<CustomerQueueTrackingDto> result = queueService.getCustomerQueueTracking(100L);
        assertEquals(1, result.size());
        CustomerQueueTrackingDto dto = result.get(0);
        assertNotNull(dto.getPredictedStartTime());
        assertNotNull(dto.getPredictedWindowEndTime());
        assertTrue(dto.getEstimatedWaitMaxMinutes() >= dto.getEstimatedWaitMinMinutes());
        assertTrue(dto.getPredictionWindowText().contains("expected to begin between"));
        assertEquals("MODERATE", dto.getPredictionConfidence());
        assertEquals(4, dto.getHistoricalSampleCount());
    }

    @Test
    void smartWorkloadBalancingRespectsSpecializationAndRecommendsLighterProvider() {
        LocalDate today = LocalDate.now();
        TimeSlot openSlot = new TimeSlot();
        openSlot.setId(90L);
        openSlot.setSlotDate(today);
        openSlot.setStartTime(LocalTime.of(14, 0));
        openSlot.setEndTime(LocalTime.of(14, 15));
        openSlot.setMaxCapacity(2);
        openSlot.setBookedCount(0);
        openSlot.setStatus(SlotStatus.AVAILABLE);

        // Busy provider has 8 active bookings today (80% of 10 maxDaily)
        List<Appointment> busyAppts = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Appointment a = new Appointment();
            a.setId(500L + i);
            a.setProvider(busyCardio);
            a.setTimeSlot(openSlot);
            a.setStatus(AppointmentStatus.BOOKED);
            busyAppts.add(a);
        }

        // Calm Dermatology provider has 0 bookings but WRONG specialization; Calm Cardio has 1 booking
        Appointment calmAppt = new Appointment();
        calmAppt.setId(600L);
        calmAppt.setProvider(calmCardio);
        calmAppt.setTimeSlot(openSlot);
        calmAppt.setStatus(AppointmentStatus.BOOKED);
        busyAppts.add(calmAppt);

        when(providerRepository.searchProviders(null, null, false))
                .thenReturn(List.of(busyCardio, calmCardio, dermProvider));
        when(appointmentRepository.findBySlotDateBetween(any(), any())).thenReturn(busyAppts);
        when(appointmentRepository.findAllBySlotDateWithDetails(today)).thenReturn(busyAppts);
        when(timeSlotRepository.countByProviderIdAndSlotDateGreaterThanEqualAndStatus(5L, today, SlotStatus.AVAILABLE)).thenReturn(1L);
        when(timeSlotRepository.countByProviderIdAndSlotDateGreaterThanEqualAndStatus(6L, today, SlotStatus.AVAILABLE)).thenReturn(5L);
        when(timeSlotRepository.countByProviderIdAndSlotDateGreaterThanEqualAndStatus(7L, today, SlotStatus.AVAILABLE)).thenReturn(6L);
        when(branchRepository.searchBranches(null, true)).thenReturn(List.of(branch));

        List<ProviderCrowdInsightDto> insights = intelligenceService.getProviderCrowdAndWorkloadInsights(today, null, null);
        ProviderCrowdInsightDto busyDto = insights.stream().filter(p -> p.getProviderId().equals(5L)).findFirst().orElseThrow();
        ProviderCrowdInsightDto dermDto = insights.stream().filter(p -> p.getProviderId().equals(7L)).findFirst().orElseThrow();

        assertEquals("HIGH", busyDto.getExpectedCrowdLevel());
        assertEquals("HIGH", busyDto.getWorkloadLevel());
        // Must pick calmCardio (Cardiology), NEVER dermProvider (Dermatology)
        assertEquals(6L, busyDto.getRecommendedAlternativeProviderId());
        assertEquals("Dr. Patel", busyDto.getRecommendedAlternativeProviderName());
        assertNull(dermDto.getRecommendedAlternativeProviderId());

        CrowdOverviewDto overview = intelligenceService.getCrowdAndWorkloadOverview(today);
        assertEquals(7, overview.getDailyForecast().size());
        assertEquals(1, overview.getBranchDemand().size());
        assertEquals(1, overview.getWorkloadRecommendations().size());
    }
}
