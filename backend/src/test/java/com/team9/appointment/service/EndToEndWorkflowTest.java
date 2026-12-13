package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.appointment.CreateAppointmentRequest;
import com.team9.appointment.dto.auth.RegisterRequest;
import com.team9.appointment.dto.auth.UserSummaryDto;
import com.team9.appointment.dto.queue.CustomerQueueTrackingDto;
import com.team9.appointment.dto.queue.QrCheckInRequest;
import com.team9.appointment.dto.queue.QrCheckInResponseDto;
import com.team9.appointment.dto.queue.QueueEntryDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.ProviderBreakRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.security.JwtUtil;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Stateful in-memory end-to-end verification of Workflows 1-5:
 * registration -> manual login -> booking -> QR check-in -> live queue -> callNext -> complete / cancel / reschedule.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EndToEndWorkflowTest {

    @Mock private UserRepository userRepository;
    @Mock private ProviderRepository providerRepository;
    @Mock private TimeSlotRepository timeSlotRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private NotificationService notificationService;
    @Mock private WaitlistService waitlistService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private ProviderReviewRepository reviewRepository;
    @Mock private ProviderHolidayRepository holidayRepository;
    @Mock private ProviderBreakRepository breakRepository;
    @Mock private ProviderLeaveRepository leaveRepository;
    @Mock private QueueRealtimeService queueRealtimeService;
    @Mock private AuditLogService auditLogService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtUtil jwtUtil;

    private AuthService authService;
    private AppointmentService appointmentService;
    private QueueService queueService;

    private final Map<Long, User> userStore = new LinkedHashMap<>();
    private final Map<Long, TimeSlot> slotStore = new LinkedHashMap<>();
    private final Map<Long, Appointment> apptStore = new LinkedHashMap<>();
    private final AtomicLong idGen = new AtomicLong(100);

    private Provider provider;
    private User providerUser;
    private TimeSlot slot1;
    private TimeSlot slot2;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, providerRepository, passwordEncoder, authenticationManager, jwtUtil, auditLogService);
        appointmentService = new AppointmentService(
                appointmentRepository, timeSlotRepository, userRepository, providerRepository,
                notificationService, waitlistService, eventPublisher, reviewRepository,
                holidayRepository, breakRepository, leaveRepository, queueRealtimeService, auditLogService
        );
        queueService = new QueueService(
                appointmentRepository, providerRepository, timeSlotRepository, userRepository,
                passwordEncoder, notificationService, waitlistService, eventPublisher,
                queueRealtimeService, reviewRepository, auditLogService
        );

        when(passwordEncoder.encode(any())).thenReturn("hashed-pw");

        providerUser = new User();
        providerUser.setId(20L);
        providerUser.setFullName("Dr. Kavya Rao");
        providerUser.setEmail("kavya@clinic.com");
        providerUser.setRole(Role.PROVIDER);
        providerUser.setIsActive(true);
        userStore.put(20L, providerUser);

        provider = new Provider();
        provider.setId(5L);
        provider.setUser(providerUser);
        provider.setSpecialization("Cardiology");
        provider.setDepartmentOrCategory("Cardiology");
        provider.setAvgServiceMinutes(15);
        provider.setMaxDailyAppointments(20);
        provider.setWorkStartTime(LocalTime.of(0, 0));
        provider.setWorkEndTime(LocalTime.of(23, 59));
        provider.setWorkingDays("MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY");
        provider.setIsAvailable(true);

        LocalDate today = LocalDate.now();
        LocalTime t1 = LocalTime.now().isBefore(LocalTime.of(22, 0))
                ? LocalTime.now().plusMinutes(30).withSecond(0).withNano(0)
                : LocalTime.of(23, 0);
        slot1 = new TimeSlot();
        slot1.setId(301L);
        slot1.setProvider(provider);
        slot1.setSlotDate(today);
        slot1.setStartTime(t1);
        slot1.setEndTime(t1.plusMinutes(25));
        slot1.setMaxCapacity(1);
        slot1.setBookedCount(0);
        slot1.setStatus(SlotStatus.AVAILABLE);
        slotStore.put(301L, slot1);

        LocalTime t2 = t1.plusMinutes(30);
        slot2 = new TimeSlot();
        slot2.setId(302L);
        slot2.setProvider(provider);
        slot2.setSlotDate(today);
        slot2.setStartTime(t2);
        slot2.setEndTime(t2.plusMinutes(25));
        slot2.setMaxCapacity(1);
        slot2.setBookedCount(0);
        slot2.setStatus(SlotStatus.AVAILABLE);
        slotStore.put(302L, slot2);

        // Stateful repository stubs
        when(userRepository.existsByEmail(any())).thenAnswer(inv -> {
            String em = inv.getArgument(0);
            return userStore.values().stream().anyMatch(u -> u.getEmail().equalsIgnoreCase(em));
        });
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) u.setId(idGen.incrementAndGet());
            userStore.put(u.getId(), u);
            return u;
        });
        when(userRepository.findById(any())).thenAnswer(inv -> Optional.ofNullable(userStore.get(inv.getArgument(0))));

        when(timeSlotRepository.findByIdForUpdate(any())).thenAnswer(inv -> Optional.ofNullable(slotStore.get(inv.getArgument(0))));
        when(timeSlotRepository.save(any(TimeSlot.class))).thenAnswer(inv -> {
            TimeSlot s = inv.getArgument(0);
            slotStore.put(s.getId(), s);
            return s;
        });

        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            if (a.getId() == null) a.setId(idGen.incrementAndGet());
            apptStore.put(a.getId(), a);
            return a;
        });
        when(appointmentRepository.findByIdWithDetails(any())).thenAnswer(inv -> Optional.ofNullable(apptStore.get(inv.getArgument(0))));
        when(appointmentRepository.findByQrTokenWithDetails(any())).thenAnswer(inv -> {
            String qr = inv.getArgument(0);
            return apptStore.values().stream().filter(a -> qr.equals(a.getQrToken())).findFirst();
        });
        when(appointmentRepository.findActiveByCustomerIdWithDetails(any(), any())).thenAnswer(inv -> {
            Long cid = inv.getArgument(0);
            List<AppointmentStatus> statuses = inv.getArgument(1);
            return apptStore.values().stream()
                    .filter(a -> a.getCustomer().getId().equals(cid) && statuses.contains(a.getStatus()))
                    .toList();
        });
        when(appointmentRepository.findByProviderAndDateAndStatusIn(any(), any(), any())).thenAnswer(inv -> {
            Long pid = inv.getArgument(0);
            LocalDate d = inv.getArgument(1);
            List<AppointmentStatus> statuses = inv.getArgument(2);
            return new ArrayList<>(apptStore.values().stream()
                    .filter(a -> a.getProvider().getId().equals(pid)
                            && a.getTimeSlot().getSlotDate().equals(d)
                            && statuses.contains(a.getStatus()))
                    .toList());
        });
        when(providerRepository.findByIdWithUser(5L)).thenReturn(Optional.of(provider));
        when(providerRepository.findByUserIdWithUser(20L)).thenReturn(Optional.of(provider));
        when(holidayRepository.existsByProviderIdAndHolidayDate(any(), any())).thenReturn(false);
        when(leaveRepository.findByProviderIdAndActiveTrueOrderByStartDateAsc(any())).thenReturn(Collections.emptyList());
        when(breakRepository.findByProviderIdOrderByStartTimeAsc(any())).thenReturn(Collections.emptyList());
    }

    @Test
    void fullCustomerAndProviderEndToEndJourney_BookQrCheckInCallNextComplete_RescheduleAndCancel() {
        // WORKFLOW 1: Register User (no auto-login token)
        RegisterRequest reg = new RegisterRequest();
        reg.setFullName("E2E Patient");
        reg.setEmail("e2e@patient.com");
        reg.setPassword("Secret123!");
        reg.setPhone("9876543210");
        UserSummaryDto regUser = authService.register(reg);
        assertEquals("e2e@patient.com", regUser.getEmail());
        User cust = userStore.get(regUser.getId());
        CustomUserDetails custActor = new CustomUserDetails(cust);
        CustomUserDetails provActor = new CustomUserDetails(providerUser);

        // WORKFLOW 2: Book Slot 1 -> verifies slot becomes FULL, token & QR generated
        CreateAppointmentRequest bookReq = new CreateAppointmentRequest();
        bookReq.setTimeSlotId(301L);
        bookReq.setReason("Annual consultation");
        AppointmentResponseDto booked = appointmentService.bookAppointment(cust.getId(), bookReq);

        assertEquals(AppointmentStatus.BOOKED, booked.getStatus());
        assertNotNull(booked.getQrToken());
        assertTrue(booked.getQrCodePayload().startsWith("T9QR:"));
        assertEquals(SlotStatus.FULL, slot1.getStatus());
        assertEquals(1, slot1.getBookedCount());

        // WORKFLOW 3: QR Check-in -> Live Tracking -> Call Next -> Complete
        QrCheckInRequest qrReq = new QrCheckInRequest();
        qrReq.setQrPayload(booked.getQrCodePayload());
        QrCheckInResponseDto qrRes = queueService.checkInByQr(qrReq, provActor);
        assertEquals(AppointmentStatus.CHECKED_IN, qrRes.getQueueEntry().getStatus());

        List<CustomerQueueTrackingDto> tracking = queueService.getCustomerQueueTracking(cust.getId());
        assertEquals(1, tracking.size());
        assertEquals(1, tracking.get(0).getQueuePosition());

        QueueEntryDto serving = queueService.callNextCustomer(providerUser.getId(), LocalDate.now(), provActor);
        assertEquals(AppointmentStatus.SERVING, serving.getStatus());

        QueueEntryDto completed = queueService.completeAppointment(booked.getId(), provActor);
        assertEquals(AppointmentStatus.COMPLETED, completed.getStatus());

        // WORKFLOW 5 & 4: Book Slot 1 again for Reschedule -> Reschedule to Slot 2 -> Cancel
        slot1.setBookedCount(0);
        slot1.setStatus(SlotStatus.AVAILABLE);
        CreateAppointmentRequest bookReq2 = new CreateAppointmentRequest();
        bookReq2.setTimeSlotId(301L);
        AppointmentResponseDto booked2 = appointmentService.bookAppointment(cust.getId(), bookReq2);
        assertEquals(SlotStatus.FULL, slot1.getStatus());

        AppointmentResponseDto rescheduled = appointmentService.rescheduleAppointment(booked2.getId(), 302L, custActor);
        assertNotEquals(301L, rescheduled.getTimeSlotId());
        assertEquals(302L, rescheduled.getTimeSlotId());
        assertEquals(SlotStatus.AVAILABLE, slot1.getStatus()); // Old slot released cleanly
        assertEquals(SlotStatus.FULL, slot2.getStatus());      // New slot occupied cleanly

        AppointmentResponseDto cancelled = appointmentService.cancelAppointment(booked2.getId(), custActor);
        assertEquals(AppointmentStatus.CANCELLED, cancelled.getStatus());
        assertEquals(SlotStatus.AVAILABLE, slot2.getStatus()); // Released upon cancel
        verify(waitlistService).notifyNextEligibleCustomer(slot2);
    }
}
