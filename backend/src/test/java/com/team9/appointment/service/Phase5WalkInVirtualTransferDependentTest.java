package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.appointment.CreateAppointmentRequest;
import com.team9.appointment.dto.auth.DependentProfileDto;
import com.team9.appointment.dto.auth.SaveDependentRequest;
import com.team9.appointment.dto.queue.QueueEntryDto;
import com.team9.appointment.dto.queue.TransferQueueRequest;
import com.team9.appointment.dto.queue.WalkInBookingRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.DependentProfile;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.entity.enums.VisitMode;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.DependentProfileRepository;
import com.team9.appointment.repository.ProviderBreakRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.math.BigDecimal;
import java.time.LocalDate;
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
class Phase5WalkInVirtualTransferDependentTest {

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
    @Mock private DependentProfileRepository dependentRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AppointmentService buildAppointmentService() {
        AppointmentService svc = new AppointmentService(
                appointmentRepository, timeSlotRepository, userRepository, providerRepository,
                notificationService, waitlistService, eventPublisher, reviewRepository,
                holidayRepository, breakRepository, leaveRepository, queueRealtimeService, auditLogService
        );
        svc.setDependentProfileRepository(dependentRepository);
        return svc;
    }

    private QueueService buildQueueService() {
        QueueService svc = new QueueService(
                appointmentRepository, providerRepository, timeSlotRepository, userRepository,
                passwordEncoder, notificationService, waitlistService, eventPublisher,
                queueRealtimeService, reviewRepository, auditLogService
        );
        svc.setScheduleRepositories(holidayRepository, leaveRepository);
        return svc;
    }

    private User makeUser(Long id, String name, Role role) {
        User u = new User();
        u.setId(id);
        u.setFullName(name);
        u.setEmail(name.toLowerCase().replaceAll("\\s+", "") + "@example.com");
        u.setPhone("9876543210");
        u.setRole(role);
        u.setIsActive(true);
        return u;
    }

    private Provider makeProvider(Long id, User user, String spec) {
        Provider p = new Provider();
        p.setId(id);
        p.setUser(user);
        p.setSpecialization(spec);
        p.setDepartmentOrCategory("Healthcare");
        p.setClinicOrLocation("Room 201");
        p.setConsultationFee(new BigDecimal("500.00"));
        p.setAvgServiceMinutes(15);
        p.setIsAvailable(true);
        Branch b = new Branch();
        b.setId(1L);
        b.setName("Main Clinic");
        b.setAddress("MG Road");
        b.setCity("Pune");
        p.setBranch(b);
        return p;
    }

    @Test
    void bookAppointment_virtualAndDependent_setsMeetingUrlAndVisitorDetails() {
        User customer = makeUser(10L, "Meera Joshi", Role.CUSTOMER);
        User docUser = makeUser(20L, "Dr Priya Nair", Role.PROVIDER);
        Provider provider = makeProvider(2L, docUser, "Dermatology");

        TimeSlot slot = new TimeSlot();
        slot.setId(50L);
        slot.setProvider(provider);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));
        slot.setMaxCapacity(2);
        slot.setBookedCount(0);
        slot.setStatus(SlotStatus.AVAILABLE);

        DependentProfile dep = new DependentProfile();
        dep.setId(7L);
        dep.setUser(customer);
        dep.setFullName("Aarav Jr");
        dep.setRelationship("Child");
        dep.setAge(8);

        when(timeSlotRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(slot));
        when(userRepository.findById(10L)).thenReturn(Optional.of(customer));
        when(dependentRepository.findByIdAndUserId(7L, 10L)).thenReturn(Optional.of(dep));
        when(holidayRepository.existsByProviderIdAndHolidayDate(2L, slot.getSlotDate())).thenReturn(false);
        when(leaveRepository.findOverlappingLeaves(2L, slot.getSlotDate(), slot.getSlotDate())).thenReturn(List.of());
        when(breakRepository.findByProviderIdOrderByStartTimeAsc(2L)).thenReturn(List.of());
        when(appointmentRepository.existsByCustomerIdAndTimeSlotIdAndStatusIn(eq(10L), eq(50L), anyList())).thenReturn(false);
        when(appointmentRepository.existsCustomerTimeOverlap(eq(10L), any(), any(), any(), anyList())).thenReturn(false);
        when(appointmentRepository.findMaxTokenNumberForProviderAndDate(2L, slot.getSlotDate())).thenReturn(3);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(300L);
            return a;
        });

        CreateAppointmentRequest req = new CreateAppointmentRequest();
        req.setTimeSlotId(50L);
        req.setVisitMode(VisitMode.VIRTUAL);
        req.setDependentProfileId(7L);
        req.setReason("Pediatric rash consult");

        AppointmentResponseDto res = buildAppointmentService().bookAppointment(10L, req);

        assertEquals(VisitMode.VIRTUAL, res.getVisitMode());
        assertNotNull(res.getMeetingUrl());
        assertTrue(res.getMeetingUrl().startsWith("https://meet.jit.si/QueueFlow-"));
        assertEquals(7L, res.getDependentProfileId());
        assertEquals("Aarav Jr", res.getPatientName());
        assertEquals("Child", res.getPatientRelationship());
    }

    @Test
    void bookAppointment_rejectsDependentOwnedByAnotherCustomer() {
        User customer = makeUser(10L, "Meera Joshi", Role.CUSTOMER);
        User docUser = makeUser(20L, "Dr Priya Nair", Role.PROVIDER);
        Provider provider = makeProvider(2L, docUser, "Dermatology");

        TimeSlot slot = new TimeSlot();
        slot.setId(50L);
        slot.setProvider(provider);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));
        slot.setMaxCapacity(2);
        slot.setBookedCount(0);
        slot.setStatus(SlotStatus.AVAILABLE);

        when(timeSlotRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(slot));
        when(userRepository.findById(10L)).thenReturn(Optional.of(customer));
        when(holidayRepository.existsByProviderIdAndHolidayDate(2L, slot.getSlotDate())).thenReturn(false);
        when(leaveRepository.findOverlappingLeaves(2L, slot.getSlotDate(), slot.getSlotDate())).thenReturn(List.of());
        when(breakRepository.findByProviderIdOrderByStartTimeAsc(2L)).thenReturn(List.of());
        when(appointmentRepository.existsByCustomerIdAndTimeSlotIdAndStatusIn(eq(10L), eq(50L), anyList())).thenReturn(false);
        when(appointmentRepository.existsCustomerTimeOverlap(eq(10L), any(), any(), any(), anyList())).thenReturn(false);
        when(dependentRepository.findByIdAndUserId(99L, 10L)).thenReturn(Optional.empty());

        CreateAppointmentRequest req = new CreateAppointmentRequest();
        req.setTimeSlotId(50L);
        req.setDependentProfileId(99L);

        assertThrows(BadRequestException.class, () -> buildAppointmentService().bookAppointment(10L, req));
    }

    @Test
    void createWalkInBooking_virtualMode_includesQrPassAndMeetingUrl() {
        User admin = makeUser(1L, "Desk Admin", Role.ADMIN);
        CustomUserDetails actor = new CustomUserDetails(admin);
        User docUser = makeUser(20L, "Dr Priya Nair", Role.PROVIDER);
        Provider provider = makeProvider(2L, docUser, "Dermatology");

        TimeSlot slot = new TimeSlot();
        slot.setId(60L);
        slot.setProvider(provider);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(11, 0));
        slot.setEndTime(LocalTime.of(11, 30));
        slot.setMaxCapacity(3);
        slot.setBookedCount(0);
        slot.setStatus(SlotStatus.AVAILABLE);

        when(timeSlotRepository.findByIdForUpdate(60L)).thenReturn(Optional.of(slot));
        when(passwordEncoder.encode(any())).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(88L);
            return u;
        });
        when(appointmentRepository.findMaxTokenNumberForProviderAndDate(2L, slot.getSlotDate())).thenReturn(4);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(401L);
            return a;
        });

        WalkInBookingRequest req = new WalkInBookingRequest();
        req.setTimeSlotId(60L);
        req.setCustomerName("Rohan Verma");
        req.setCustomerPhone("9822001122");
        req.setVisitMode(VisitMode.VIRTUAL);

        QueueEntryDto created = buildQueueService().createWalkInBooking(req, actor);

        assertEquals(VisitMode.VIRTUAL, created.getVisitMode());
        assertNotNull(created.getMeetingUrl());
        assertNotNull(created.getQrToken());
        assertTrue(created.getQrCodePayload().startsWith("T9QR:"));
        assertEquals("Dr Priya Nair", created.getProviderName());
        assertEquals(5, created.getTokenNumber());
    }

    @Test
    void transferAppointmentQueue_movesVisitorToPeerProviderAndNotifies() {
        User customer = makeUser(10L, "Meera Joshi", Role.CUSTOMER);
        User doc1User = makeUser(20L, "Dr Priya Nair", Role.PROVIDER);
        User doc2User = makeUser(21L, "Dr Vikram Rao", Role.PROVIDER);
        Provider oldProv = makeProvider(2L, doc1User, "General Medicine");
        Provider targetProv = makeProvider(3L, doc2User, "General Medicine");
        CustomUserDetails actor = new CustomUserDetails(doc1User);

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        TimeSlot oldSlot = new TimeSlot();
        oldSlot.setId(50L);
        oldSlot.setProvider(oldProv);
        oldSlot.setSlotDate(tomorrow);
        oldSlot.setStartTime(LocalTime.of(10, 0));
        oldSlot.setEndTime(LocalTime.of(10, 30));
        oldSlot.setMaxCapacity(1);
        oldSlot.setBookedCount(1);
        oldSlot.setStatus(SlotStatus.FULL);

        TimeSlot targetSlot = new TimeSlot();
        targetSlot.setId(51L);
        targetSlot.setProvider(targetProv);
        targetSlot.setSlotDate(tomorrow);
        targetSlot.setStartTime(LocalTime.of(10, 30));
        targetSlot.setEndTime(LocalTime.of(11, 0));
        targetSlot.setMaxCapacity(2);
        targetSlot.setBookedCount(0);
        targetSlot.setStatus(SlotStatus.AVAILABLE);

        Appointment appt = new Appointment();
        appt.setId(500L);
        appt.setBookingReference("T9-20261214-ABCD");
        appt.setCustomer(customer);
        appt.setProvider(oldProv);
        appt.setTimeSlot(oldSlot);
        appt.setTokenNumber(2);
        appt.setStatus(AppointmentStatus.CHECKED_IN);

        when(appointmentRepository.findByIdWithDetails(500L)).thenReturn(Optional.of(appt));
        when(providerRepository.findByIdWithUser(3L)).thenReturn(Optional.of(targetProv));
        when(holidayRepository.existsByProviderIdAndHolidayDate(3L, tomorrow)).thenReturn(false);
        when(leaveRepository.findOverlappingLeaves(3L, tomorrow, tomorrow)).thenReturn(List.of());
        when(timeSlotRepository.findByProviderIdAndSlotDateOrderByStartTimeAsc(3L, tomorrow))
                .thenReturn(List.of(targetSlot));
        when(timeSlotRepository.findByIdForUpdate(51L)).thenReturn(Optional.of(targetSlot));
        when(timeSlotRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(oldSlot));
        when(appointmentRepository.findMaxTokenNumberForProviderAndDate(3L, tomorrow)).thenReturn(6);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(appointmentRepository.findByProviderAndDateAndStatusIn(eq(3L), eq(tomorrow), anyList()))
                .thenReturn(List.of(appt));
        when(appointmentRepository.findByProviderAndDateAndStatusIn(eq(2L), eq(tomorrow), anyList()))
                .thenReturn(List.of());

        TransferQueueRequest req = new TransferQueueRequest();
        req.setTargetProviderId(3L);
        req.setReason("Peer provider has immediate capacity");

        QueueEntryDto transferred = buildQueueService().transferAppointmentQueue(500L, req, actor);

        assertEquals(3L, transferred.getProviderId());
        assertEquals("Dr Vikram Rao", transferred.getProviderName());
        assertEquals(7, transferred.getTokenNumber());
        assertEquals(SlotStatus.AVAILABLE, oldSlot.getStatus());
        assertEquals(0, oldSlot.getBookedCount());
        assertEquals(1, targetSlot.getBookedCount());
        verify(queueRealtimeService).publishQueueChanged(2L, tomorrow, "QUEUE_TRANSFERRED_OUT");
        verify(queueRealtimeService).publishQueueChanged(3L, tomorrow, "QUEUE_TRANSFERRED_IN");
        verify(notificationService, atLeastOnce()).sendNotification(eq(customer), any(), any(), any(), eq(500L));
    }

    @Test
    void transferAppointmentQueue_rejectsCurrentlyServingAppointment() {
        User customer = makeUser(10L, "Meera Joshi", Role.CUSTOMER);
        User doc1User = makeUser(20L, "Dr Priya Nair", Role.PROVIDER);
        Provider oldProv = makeProvider(2L, doc1User, "General Medicine");
        CustomUserDetails actor = new CustomUserDetails(doc1User);

        Appointment appt = new Appointment();
        appt.setId(501L);
        appt.setCustomer(customer);
        appt.setProvider(oldProv);
        appt.setStatus(AppointmentStatus.SERVING);

        when(appointmentRepository.findByIdWithDetails(501L)).thenReturn(Optional.of(appt));

        TransferQueueRequest req = new TransferQueueRequest();
        req.setTargetProviderId(3L);

        assertThrows(ConflictException.class, () -> buildQueueService().transferAppointmentQueue(501L, req, actor));
    }

    @Test
    void dependentService_createAndListWorksForOwner() {
        User customer = makeUser(10L, "Meera Joshi", Role.CUSTOMER);
        when(userRepository.findById(10L)).thenReturn(Optional.of(customer));
        when(dependentRepository.save(any(DependentProfile.class))).thenAnswer(inv -> {
            DependentProfile d = inv.getArgument(0);
            d.setId(12L);
            return d;
        });

        SaveDependentRequest req = new SaveDependentRequest();
        req.setFullName("Ramesh Joshi");
        req.setRelationship("Parent");
        req.setAge(68);
        req.setNotes("Wheelchair access preferred");

        DependentService svc = new DependentService(dependentRepository, userRepository);
        DependentProfileDto dto = svc.createDependent(10L, req);

        assertEquals(12L, dto.getId());
        assertEquals("Ramesh Joshi", dto.getFullName());
        assertEquals("Parent", dto.getRelationship());
        assertEquals(68, dto.getAge());
    }
}
