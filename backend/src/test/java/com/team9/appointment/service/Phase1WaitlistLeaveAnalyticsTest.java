package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.admin.AuditLogDto;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.provider.CreateProviderLeaveRequest;
import com.team9.appointment.dto.provider.ProviderLeaveResponseDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.AuditLog;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderLeave;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.WaitingList;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.LeaveType;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.entity.enums.WaitingListStatus;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.AuditLogRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.repository.WaitingListRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class Phase1WaitlistLeaveAnalyticsTest {

    @Mock
    private WaitingListRepository waitingListRepository;
    @Mock
    private ProviderRepository providerRepository;
    @Mock
    private TimeSlotRepository timeSlotRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private QueueRealtimeService queueRealtimeService;
    @Mock
    private AuditLogService auditLogService;

    @Mock
    private ProviderLeaveRepository leaveRepository;
    @Mock
    private AppointmentService appointmentService;
    @Mock
    private ProviderService providerService;
    @Mock
    private SlotService slotService;

    @InjectMocks
    private WaitlistService waitlistService;

    @InjectMocks
    private ProviderLeaveService providerLeaveService;

    private User customer1;
    private User customer2;
    private Provider provider;
    private TimeSlot openSlot;

    @BeforeEach
    void setUp() {
        User provUser = new User();
        provUser.setId(10L);
        provUser.setFullName("Dr. Sharma");
        provUser.setEmail("sharma@team9.com");
        provUser.setRole(Role.PROVIDER);

        provider = new Provider();
        provider.setId(5L);
        provider.setUser(provUser);
        provider.setSpecialization("Cardiology");
        provider.setClinicOrLocation("Main Clinic");
        provider.setAvgServiceMinutes(20);

        customer1 = new User();
        customer1.setId(101L);
        customer1.setFullName("Alice Rao");
        customer1.setEmail("alice@test.com");
        customer1.setPhone("9876543210");
        customer1.setRole(Role.CUSTOMER);

        customer2 = new User();
        customer2.setId(102L);
        customer2.setFullName("Bob Nair");
        customer2.setEmail("bob@test.com");
        customer2.setPhone("9876543211");
        customer2.setRole(Role.CUSTOMER);

        openSlot = new TimeSlot();
        openSlot.setId(77L);
        openSlot.setProvider(provider);
        openSlot.setSlotDate(LocalDate.now().plusDays(1));
        openSlot.setStartTime(LocalTime.of(10, 0));
        openSlot.setEndTime(LocalTime.of(10, 30));
        openSlot.setMaxCapacity(1);
        openSlot.setBookedCount(0);
        openSlot.setStatus(SlotStatus.AVAILABLE);
    }

    @Test
    void notifyNextEligibleCustomer_createsTimedOfferAndBlocksDuplicateOffers() {
        WaitingList waiter = new WaitingList();
        waiter.setId(301L);
        waiter.setCustomer(customer1);
        waiter.setProvider(provider);
        waiter.setDesiredDate(openSlot.getSlotDate());
        waiter.setStatus(WaitingListStatus.WAITING);

        when(waitingListRepository.existsActiveOfferForSlot(eq(openSlot.getId()), any(LocalDateTime.class)))
                .thenReturn(false);
        when(waitingListRepository.findNextEligibleWaiters(provider.getId(), openSlot.getSlotDate(), openSlot.getId()))
                .thenReturn(List.of(waiter));
        when(waitingListRepository.save(any(WaitingList.class))).thenAnswer(inv -> inv.getArgument(0));

        waitlistService.notifyNextEligibleCustomer(openSlot);

        assertEquals(WaitingListStatus.NOTIFIED, waiter.getStatus());
        assertEquals(openSlot, waiter.getOfferedSlot());
        assertNotNull(waiter.getOfferedAt());
        assertNotNull(waiter.getOfferExpiresAt());
        assertTrue(waiter.getOfferExpiresAt().isAfter(LocalDateTime.now().plusMinutes(5)));

        verify(notificationService).sendNotification(
                eq(customer1), any(), any(), eq(NotificationType.WAITLIST), eq(301L));
        ArgumentCaptor<AppointmentSmsEvent> smsCaptor = ArgumentCaptor.forClass(AppointmentSmsEvent.class);
        verify(eventPublisher).publishEvent(smsCaptor.capture());
        assertEquals(AppointmentSmsEvent.EventType.WAITLIST_OFFER, smsCaptor.getValue().eventType());
        verify(auditLogService).logSystem(eq("WAITLIST_OFFERED"), eq("WAITLIST"), eq(301L), eq("WL-301"), any());

        // Second concurrent call for the same slot must be ignored when active offer exists
        clearInvocations(waitingListRepository);
        when(waitingListRepository.existsActiveOfferForSlot(eq(openSlot.getId()), any(LocalDateTime.class)))
                .thenReturn(true);
        waitlistService.notifyNextEligibleCustomer(openSlot);
        verify(waitingListRepository, never()).findNextEligibleWaiters(any(), any(), any());
    }

    @Test
    void acceptWaitlistOffer_locksSlotAndBooksAppointment() {
        WaitingList offer = new WaitingList();
        offer.setId(301L);
        offer.setCustomer(customer1);
        offer.setProvider(provider);
        offer.setDesiredDate(openSlot.getSlotDate());
        offer.setStatus(WaitingListStatus.NOTIFIED);
        offer.setOfferedSlot(openSlot);
        offer.setOfferExpiresAt(LocalDateTime.now().plusMinutes(9));

        when(waitingListRepository.findByIdWithDetails(301L)).thenReturn(Optional.of(offer));
        when(timeSlotRepository.findByIdForUpdate(openSlot.getId())).thenReturn(Optional.of(openSlot));
        when(appointmentRepository.existsCustomerTimeOverlap(any(), any(), any(), any(), anyList())).thenReturn(false);
        when(appointmentRepository.findMaxTokenNumberForProviderAndDate(provider.getId(), openSlot.getSlotDate()))
                .thenReturn(4);
        when(appointmentRepository.existsByBookingReference(any())).thenReturn(false);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(901L);
            return a;
        });

        AppointmentResponseDto dto = waitlistService.acceptWaitlistOffer(301L, customer1.getId());

        assertEquals(WaitingListStatus.BOOKED, offer.getStatus());
        assertEquals(SlotStatus.FULL, openSlot.getStatus());
        assertEquals(1, openSlot.getBookedCount());
        assertEquals(AppointmentStatus.BOOKED, dto.getStatus());
        assertEquals(5, dto.getTokenNumber());
        verify(auditLogService).log(
                eq(customer1.getId()), eq(customer1.getEmail()), eq("CUSTOMER"),
                eq("WAITLIST_ACCEPTED"), eq("APPOINTMENT"), eq(901L), any(), any()
        );
    }

    @Test
    void expireAndReallocateOffers_marksExpiredAndNotifiesNextEligibleCustomer() {
        WaitingList expiredOffer = new WaitingList();
        expiredOffer.setId(301L);
        expiredOffer.setCustomer(customer1);
        expiredOffer.setProvider(provider);
        expiredOffer.setDesiredDate(openSlot.getSlotDate());
        expiredOffer.setStatus(WaitingListStatus.NOTIFIED);
        expiredOffer.setOfferedSlot(openSlot);
        expiredOffer.setOfferExpiresAt(LocalDateTime.now().minusMinutes(2));

        WaitingList nextWaiter = new WaitingList();
        nextWaiter.setId(302L);
        nextWaiter.setCustomer(customer2);
        nextWaiter.setProvider(provider);
        nextWaiter.setDesiredDate(openSlot.getSlotDate());
        nextWaiter.setStatus(WaitingListStatus.WAITING);

        when(waitingListRepository.findExpiredOffers(any(LocalDateTime.class))).thenReturn(List.of(expiredOffer));
        when(waitingListRepository.existsActiveOfferForSlot(eq(openSlot.getId()), any(LocalDateTime.class)))
                .thenReturn(false);
        when(waitingListRepository.findNextEligibleWaiters(provider.getId(), openSlot.getSlotDate(), openSlot.getId()))
                .thenReturn(List.of(nextWaiter));
        when(waitingListRepository.save(any(WaitingList.class))).thenAnswer(inv -> inv.getArgument(0));

        waitlistService.expireAndReallocateOffers();

        assertEquals(WaitingListStatus.EXPIRED, expiredOffer.getStatus());
        assertNull(expiredOffer.getOfferedSlot());
        assertEquals(WaitingListStatus.NOTIFIED, nextWaiter.getStatus());
        assertEquals(openSlot, nextWaiter.getOfferedSlot());
        verify(auditLogService).logSystem(eq("WAITLIST_EXPIRED"), eq("WAITLIST"), eq(301L), eq("WL-301"), any());
    }

    @Test
    void applyLeave_detectsAffectedAppointmentsWithoutCancellingAndSendsAlerts() {
        CreateProviderLeaveRequest req = new CreateProviderLeaveRequest();
        req.setLeaveType(LeaveType.EMERGENCY);
        req.setStartDate(openSlot.getSlotDate());
        req.setEndDate(openSlot.getSlotDate());
        req.setReason("Urgent hospital duty");

        Appointment activeAppt = new Appointment();
        activeAppt.setId(88L);
        activeAppt.setBookingReference("T9-20261213-ABCD");
        activeAppt.setCustomer(customer1);
        activeAppt.setProvider(provider);
        activeAppt.setTimeSlot(openSlot);
        activeAppt.setStatus(AppointmentStatus.BOOKED);
        activeAppt.setTokenNumber(3);

        AppointmentResponseDto mappedAppt = new AppointmentResponseDto();
        mappedAppt.setId(88L);
        mappedAppt.setBookingReference("T9-20261213-ABCD");
        mappedAppt.setCustomerName("Alice Rao");
        mappedAppt.setStatus(AppointmentStatus.BOOKED);

        CustomUserDetails actor = mock(CustomUserDetails.class);

        when(providerRepository.findByUserIdWithUser(10L)).thenReturn(Optional.of(provider));
        when(leaveRepository.save(any(ProviderLeave.class))).thenAnswer(inv -> {
            ProviderLeave l = inv.getArgument(0);
            l.setId(55L);
            return l;
        });
        when(appointmentRepository.findByProviderAndDateBetweenWithDetails(
                provider.getId(), req.getStartDate(), req.getEndDate()))
                .thenReturn(List.of(activeAppt));
        when(appointmentService.toDto(activeAppt)).thenReturn(mappedAppt);

        ProviderLeaveResponseDto response = providerLeaveService.applyLeave(10L, req, actor);

        // Must NOT cancel existing appointments automatically
        assertEquals(AppointmentStatus.BOOKED, activeAppt.getStatus());
        assertEquals(1, response.getAffectedAppointmentsCount());
        assertEquals(LeaveType.EMERGENCY, response.getLeaveType());

        verify(notificationService).sendNotification(
                eq(customer1), any(), any(), eq(NotificationType.LEAVE_ALERT), eq(88L));
        ArgumentCaptor<AppointmentSmsEvent> smsCaptor = ArgumentCaptor.forClass(AppointmentSmsEvent.class);
        verify(eventPublisher).publishEvent(smsCaptor.capture());
        assertEquals(AppointmentSmsEvent.EventType.PROVIDER_LEAVE, smsCaptor.getValue().eventType());
        verify(auditLogService).log(
                eq(actor), eq("PROVIDER_LEAVE_CREATED"), eq("PROVIDER_LEAVE"), eq(55L), eq("LV-55"), any());
    }

    @Test
    void auditLogService_logsSystemRecordAndFiltersSearch() {
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);
        AuditLogService standaloneAudit = new AuditLogService(auditRepo);

        standaloneAudit.logSystem("LOGIN_SUCCESS", "USER", 10L, "sharma@team9.com", "Signed in");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditRepo).save(captor.capture());
        assertEquals("SYSTEM", captor.getValue().getActorEmail());
        assertEquals("LOGIN_SUCCESS", captor.getValue().getActionType());

        AuditLog row = new AuditLog();
        row.setId(1L);
        row.setActorEmail("admin@example.com");
        row.setActionType("APPOINTMENT_BOOKED");
        row.setEntityType("APPOINTMENT");
        row.setRecordReference("T9-REF");
        when(auditRepo.searchLogs(any(), any(), any(), eq("APPOINTMENT_BOOKED"), eq("T9")))
                .thenReturn(List.of(row));

        List<AuditLogDto> results = standaloneAudit.searchLogs(
                LocalDate.now(), LocalDate.now(), null, " APPOINTMENT_BOOKED ", " T9 ");
        assertEquals(1, results.size());
        assertEquals("T9-REF", results.get(0).getRecordReference());
    }
}
