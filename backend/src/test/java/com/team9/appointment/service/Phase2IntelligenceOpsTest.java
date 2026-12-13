package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.intelligence.DigitalQueueTwinDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.BranchRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class Phase2IntelligenceOpsTest {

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

    @Test
    void digitalQueueTwinBuildsRealLanesWithServingNextAndWaitingSequence() {
        QueueService queueService = new QueueService(
                appointmentRepository, providerRepository, timeSlotRepository, userRepository,
                passwordEncoder, notificationService, waitlistService, eventPublisher,
                queueRealtimeService, reviewRepository, auditLogService
        );
        PredictiveIntelligenceService intelligenceService = new PredictiveIntelligenceService(
                providerRepository, appointmentRepository, timeSlotRepository, branchRepository, queueService
        );

        Branch branch = new Branch();
        branch.setId(1L);
        branch.setName("City Center");
        branch.setCity("Bengaluru");

        User pu = new User();
        pu.setId(50L);
        pu.setFullName("Dr. Kavya Rao");
        pu.setRole(Role.PROVIDER);

        Provider p = new Provider();
        p.setId(10L);
        p.setUser(pu);
        p.setSpecialization("Cardiology");
        p.setDepartmentOrCategory("Cardiology");
        p.setAvgServiceMinutes(15);
        p.setMaxDailyAppointments(20);
        p.setBranch(branch);
        p.setIsAvailable(true);

        User cust = new User();
        cust.setId(20L);
        cust.setFullName("Patient Zero");
        cust.setRole(Role.CUSTOMER);

        LocalDate today = LocalDate.now();
        TimeSlot slot = new TimeSlot();
        slot.setId(1L);
        slot.setSlotDate(today);
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 15));

        Appointment a1 = makeAppt(1L, 1, AppointmentStatus.SERVING, cust, p, slot);
        Appointment a2 = makeAppt(2L, 2, AppointmentStatus.CHECKED_IN, cust, p, slot);
        Appointment a3 = makeAppt(3L, 3, AppointmentStatus.WAITING, cust, p, slot);

        when(providerRepository.searchProviders(null, null, false)).thenReturn(List.of(p));
        when(appointmentRepository.findByProviderAndDateAndStatusIn(eq(10L), eq(today), any()))
                .thenReturn(List.of(a1, a2, a3));
        when(appointmentRepository.findAllBySlotDateWithDetails(any())).thenReturn(List.of(a1, a2, a3));
        when(branchRepository.searchBranches(null, true)).thenReturn(List.of(branch));

        DigitalQueueTwinDto twin = intelligenceService.getDigitalQueueTwin(today, null);
        assertEquals(1, twin.getActiveQueuesCount());
        assertEquals(1, twin.getCurrentlyServingCount());
        assertEquals(2, twin.getTotalWaitingUsers());
        assertEquals("LOW", twin.getOverallCongestion());

        DigitalQueueTwinDto.ProviderQueueLane lane = twin.getLanes().get(0);
        assertEquals("MODERATE", lane.getCongestionLevel());
        assertEquals("A001", lane.getCurrentlyServingTokenCode());
        assertEquals("A002", lane.getNextTokenCode());
        assertEquals(List.of("A002", "A003"), lane.getWaitingTokenCodes());
        assertEquals("SERVING", lane.getOperationalState());
    }

    private Appointment makeAppt(Long id, int token, AppointmentStatus status, User cust, Provider p, TimeSlot slot) {
        Appointment a = new Appointment();
        a.setId(id);
        a.setTokenNumber(token);
        a.setBookingReference("T9-REF-" + id);
        a.setStatus(status);
        a.setCustomer(cust);
        a.setProvider(p);
        a.setTimeSlot(slot);
        return a;
    }
}
