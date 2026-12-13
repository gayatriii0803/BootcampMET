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

import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.queue.QrCheckInRequest;
import com.team9.appointment.dto.queue.QrCheckInResponseDto;
import com.team9.appointment.dto.queue.QueueEntryDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class QueueServiceQrPredictionTest {

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private ProviderRepository providerRepository;
    @Mock
    private TimeSlotRepository timeSlotRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private NotificationService notificationService;
    @Mock
    private WaitlistService waitlistService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private QueueRealtimeService queueRealtimeService;
    @Mock
    private ProviderReviewRepository reviewRepository;

    @InjectMocks
    private QueueService queueService;

    private Appointment buildAppointment(
            Long id,
            Long providerId,
            Long providerUserId,
            LocalDate date,
            AppointmentStatus status,
            int tokenNumber,
            String qrToken
    ) {
        User provUser = new User();
        provUser.setId(providerUserId);
        provUser.setFullName("Dr. Priya Nair");
        provUser.setRole(Role.PROVIDER);
        provUser.setIsActive(true);

        Provider prov = new Provider();
        prov.setId(providerId);
        prov.setUser(provUser);
        prov.setSpecialization("Dental Surgeon");
        prov.setDepartmentOrCategory("Healthcare");
        prov.setAvgServiceMinutes(10);
        prov.setIsAvailable(true);

        User cust = new User();
        cust.setId(50L + id);
        cust.setFullName("Customer " + id);
        cust.setEmail("cust" + id + "@example.com");
        cust.setPhone("9876543210");
        cust.setRole(Role.CUSTOMER);
        cust.setIsActive(true);

        TimeSlot slot = new TimeSlot();
        slot.setId(20L + id);
        slot.setProvider(prov);
        slot.setSlotDate(date);
        slot.setStartTime(LocalTime.of(10, 0).plusMinutes(tokenNumber * 10L));
        slot.setEndTime(LocalTime.of(10, 10).plusMinutes(tokenNumber * 10L));

        Appointment appt = new Appointment();
        appt.setId(id);
        appt.setBookingReference("T9-20261212-00" + id);
        appt.setQrToken(qrToken);
        appt.setCustomer(cust);
        appt.setProvider(prov);
        appt.setTimeSlot(slot);
        appt.setTokenNumber(tokenNumber);
        appt.setStatus(status);
        return appt;
    }

    @Test
    void qrCheckIn_marksCheckedInAndReturnsDigitalPass() {
        Appointment appt = buildAppointment(
                10L, 1L, 2L, LocalDate.now(), AppointmentStatus.BOOKED, 24, "SECURE_QR_TOKEN_123"
        );
        CustomUserDetails providerActor = new CustomUserDetails(appt.getProvider().getUser());

        when(appointmentRepository.findByQrTokenWithDetails("SECURE_QR_TOKEN_123"))
                .thenReturn(Optional.of(appt));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(appointmentRepository.findByProviderAndDateAndStatusIn(eq(1L), eq(LocalDate.now()), anyList()))
                .thenReturn(List.of(appt));
        when(appointmentRepository.findRecentCompletedWithDurationByProvider(eq(1L), any()))
                .thenReturn(List.of());

        QrCheckInRequest req = new QrCheckInRequest();
        req.setQrPayload("T9QR:SECURE_QR_TOKEN_123");

        QrCheckInResponseDto result = queueService.checkInByQr(req, providerActor);

        assertEquals(AppointmentStatus.CHECKED_IN, result.getAppointment().getStatus());
        assertEquals("A024", result.getAppointment().getTokenCode());
        assertTrue(result.getStatusMessage().contains("A024"));
        assertNotNull(result.getQueueEntry());
        verify(queueRealtimeService).publishQueueChanged(eq(1L), eq(LocalDate.now()), eq("QR_CHECK_IN"));
    }

    @Test
    void qrCheckIn_rejectsInvalidWrongProviderCancelledAndDuplicate() {
        Appointment validAppt = buildAppointment(
                11L, 1L, 2L, LocalDate.now(), AppointmentStatus.BOOKED, 5, "QR_VALID_TOKEN"
        );
        CustomUserDetails ownerProvider = new CustomUserDetails(validAppt.getProvider().getUser());

        // 1. Invalid JSON / legacy unsecure payload
        QrCheckInRequest badReq = new QrCheckInRequest();
        badReq.setQrPayload("{\"ref\":\"FAKE\"}");
        assertThrows(BadRequestException.class, () -> queueService.checkInByQr(badReq, ownerProvider));

        // 2. Non-existent QR token
        QrCheckInRequest missingReq = new QrCheckInRequest();
        missingReq.setQrPayload("T9QR:UNKNOWN_TOKEN_999");
        when(appointmentRepository.findByQrTokenWithDetails("UNKNOWN_TOKEN_999"))
                .thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> queueService.checkInByQr(missingReq, ownerProvider));

        // 3. Another provider trying to scan
        User otherProvUser = new User();
        otherProvUser.setId(999L);
        otherProvUser.setEmail("other@team9.com");
        otherProvUser.setRole(Role.PROVIDER);
        otherProvUser.setIsActive(true);
        CustomUserDetails wrongProvider = new CustomUserDetails(otherProvUser);

        QrCheckInRequest okReq = new QrCheckInRequest();
        okReq.setQrPayload("T9QR:QR_VALID_TOKEN");
        when(appointmentRepository.findByQrTokenWithDetails("QR_VALID_TOKEN"))
                .thenReturn(Optional.of(validAppt));
        assertThrows(AccessDeniedException.class, () -> queueService.checkInByQr(okReq, wrongProvider));

        // 4. Cancelled appointment
        validAppt.setStatus(AppointmentStatus.CANCELLED);
        assertThrows(ConflictException.class, () -> queueService.checkInByQr(okReq, ownerProvider));

        // 5. Duplicate check-in
        validAppt.setStatus(AppointmentStatus.CHECKED_IN);
        assertThrows(ConflictException.class, () -> queueService.checkInByQr(okReq, ownerProvider));
    }

    @Test
    void callNext_andSmartWaitPrediction_computeBlendedDurationAndPublishEvents() {
        LocalDate today = LocalDate.now();
        Appointment serving = buildAppointment(1L, 1L, 2L, today, AppointmentStatus.SERVING, 1, "QR1");
        Appointment waiting1 = buildAppointment(2L, 1L, 2L, today, AppointmentStatus.CHECKED_IN, 2, "QR2");
        Appointment waiting2 = buildAppointment(3L, 1L, 2L, today, AppointmentStatus.WAITING, 3, "QR3");
        Provider provider = serving.getProvider();

        // Historical durations: 20m and 20m -> blended with configured 10m = 0.6*20 + 0.4*10 = 16 mins
        Appointment done1 = buildAppointment(91L, 1L, 2L, today.minusDays(1), AppointmentStatus.COMPLETED, 1, "QRD1");
        done1.setStartedAt(LocalDateTime.now().minusMinutes(40));
        done1.setCompletedAt(LocalDateTime.now().minusMinutes(20));
        Appointment done2 = buildAppointment(92L, 1L, 2L, today.minusDays(1), AppointmentStatus.COMPLETED, 2, "QRD2");
        done2.setStartedAt(LocalDateTime.now().minusMinutes(30));
        done2.setCompletedAt(LocalDateTime.now().minusMinutes(10));

        when(appointmentRepository.findRecentCompletedWithDurationByProvider(eq(1L), any()))
                .thenReturn(List.of(done1, done2));
        int effective = queueService.computeEffectiveServiceMinutes(provider);
        assertEquals(16, effective);
        assertEquals(32, queueService.computeEstimatedWaitMinutes(List.of(serving, waiting1, waiting2), 2, effective));

        when(providerRepository.findByUserIdWithUser(2L)).thenReturn(Optional.of(provider));
        when(appointmentRepository.findByProviderAndDateAndStatusIn(eq(1L), eq(today), anyList()))
                .thenReturn(List.of(serving, waiting1, waiting2))
                .thenReturn(List.of(waiting1, waiting2));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomUserDetails actor = new CustomUserDetails(provider.getUser());
        QueueEntryDto next = queueService.callNextCustomer(2L, today, actor);

        assertEquals(AppointmentStatus.COMPLETED, serving.getStatus());
        assertEquals(AppointmentStatus.SERVING, next.getStatus());
        assertEquals("A002", next.getTokenCode());

        ArgumentCaptor<AppointmentSmsEvent> captor = ArgumentCaptor.forClass(AppointmentSmsEvent.class);
        verify(eventPublisher, atLeastOnce()).publishEvent(captor.capture());
        assertTrue(captor.getAllValues().stream().anyMatch(e -> e.eventType() == AppointmentSmsEvent.EventType.SERVING));
    }
}
