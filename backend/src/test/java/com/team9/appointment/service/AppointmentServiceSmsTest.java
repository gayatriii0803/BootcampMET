package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.appointment.CreateAppointmentRequest;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.ProviderBreakRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceSmsTest {

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private TimeSlotRepository timeSlotRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProviderRepository providerRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private WaitlistService waitlistService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private ProviderReviewRepository reviewRepository;
    @Mock
    private ProviderHolidayRepository holidayRepository;
    @Mock
    private ProviderBreakRepository breakRepository;
    @Mock
    private QueueRealtimeService queueRealtimeService;

    @InjectMocks
    private AppointmentService appointmentService;

    @Test
    void bookAndCancel_publishSmsEventsOnlyOnSuccess() {
        User providerUser = new User();
        providerUser.setId(2L);
        providerUser.setFullName("Dr. Priya Nair");
        providerUser.setEmail("provider@example.com");
        providerUser.setRole(Role.PROVIDER);
        providerUser.setIsActive(true);

        Provider provider = new Provider();
        provider.setId(1L);
        provider.setUser(providerUser);
        provider.setSpecialization("Dental Surgeon");
        provider.setDepartmentOrCategory("Healthcare");
        provider.setAvgServiceMinutes(15);
        provider.setIsAvailable(true);

        User customer = new User();
        customer.setId(5L);
        customer.setFullName("Aarav Sharma");
        customer.setEmail("aarav@example.com");
        customer.setPhone("9876543210");
        customer.setRole(Role.CUSTOMER);
        customer.setIsActive(true);

        TimeSlot slot = new TimeSlot();
        slot.setId(7L);
        slot.setProvider(provider);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));
        slot.setMaxCapacity(2);
        slot.setBookedCount(0);
        slot.setStatus(SlotStatus.AVAILABLE);

        when(timeSlotRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(slot));
        when(userRepository.findById(5L)).thenReturn(Optional.of(customer));
        when(appointmentRepository.existsByCustomerIdAndTimeSlotIdAndStatusIn(eq(5L), eq(7L), anyList()))
                .thenReturn(false);
        when(appointmentRepository.existsCustomerTimeOverlap(eq(5L), any(), any(), any(), anyList()))
                .thenReturn(false);
        when(appointmentRepository.findMaxTokenNumberForProviderAndDate(1L, slot.getSlotDate())).thenReturn(0);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(100L);
            return a;
        });

        CreateAppointmentRequest req = new CreateAppointmentRequest();
        req.setTimeSlotId(7L);
        req.setReason("Checkup");

        AppointmentResponseDto booked = appointmentService.bookAppointment(5L, req);
        assertEquals(1, booked.getTokenNumber());

        ArgumentCaptor<AppointmentSmsEvent> captor = ArgumentCaptor.forClass(AppointmentSmsEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertEquals(AppointmentSmsEvent.EventType.BOOKING, captor.getValue().eventType());
        assertEquals("9876543210", captor.getValue().customerPhone());

        // Now test failed booking (slot full) -> no SMS event published
        slot.setStatus(SlotStatus.FULL);
        slot.setBookedCount(2);
        assertThrows(ConflictException.class, () -> appointmentService.bookAppointment(5L, req));
        verify(eventPublisher).publishEvent(any(AppointmentSmsEvent.class)); // still only the 1 previous call
    }

    @Test
    void cancelAppointment_failsWhenAlreadyCancelled_andPublishesNoSms() {
        User providerUser = new User();
        providerUser.setId(2L);
        providerUser.setFullName("Dr. Priya Nair");
        providerUser.setRole(Role.PROVIDER);
        providerUser.setIsActive(true);

        Provider provider = new Provider();
        provider.setId(1L);
        provider.setUser(providerUser);

        User customer = new User();
        customer.setId(5L);
        customer.setFullName("Aarav Sharma");
        customer.setPhone("9876543210");
        customer.setRole(Role.CUSTOMER);
        customer.setIsActive(true);

        TimeSlot slot = new TimeSlot();
        slot.setId(7L);
        slot.setProvider(provider);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));

        Appointment appt = new Appointment();
        appt.setId(101L);
        appt.setBookingReference("T9-20261213-ABCD");
        appt.setCustomer(customer);
        appt.setProvider(provider);
        appt.setTimeSlot(slot);
        appt.setStatus(AppointmentStatus.CANCELLED);

        when(appointmentRepository.findByIdWithDetails(101L)).thenReturn(Optional.of(appt));

        CustomUserDetails actor = new CustomUserDetails(customer);
        assertThrows(ConflictException.class, () -> appointmentService.cancelAppointment(101L, actor));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void cancelAppointment_publishesCancellationSmsOnSuccess() {
        User providerUser = new User();
        providerUser.setId(2L);
        providerUser.setFullName("Dr. Priya Nair");
        providerUser.setRole(Role.PROVIDER);
        providerUser.setIsActive(true);

        Provider provider = new Provider();
        provider.setId(1L);
        provider.setUser(providerUser);
        provider.setAvgServiceMinutes(15);

        User customer = new User();
        customer.setId(5L);
        customer.setFullName("Aarav Sharma");
        customer.setPhone("9876543210");
        customer.setRole(Role.CUSTOMER);
        customer.setIsActive(true);

        TimeSlot slot = new TimeSlot();
        slot.setId(7L);
        slot.setProvider(provider);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));
        slot.setMaxCapacity(1);
        slot.setBookedCount(1);
        slot.setStatus(SlotStatus.FULL);

        Appointment appt = new Appointment();
        appt.setId(102L);
        appt.setBookingReference("T9-20261213-WXYZ");
        appt.setCustomer(customer);
        appt.setProvider(provider);
        appt.setTimeSlot(slot);
        appt.setTokenNumber(1);
        appt.setStatus(AppointmentStatus.BOOKED);

        when(appointmentRepository.findByIdWithDetails(102L)).thenReturn(Optional.of(appt));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(timeSlotRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(slot));
        when(timeSlotRepository.save(any(TimeSlot.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomUserDetails actor = new CustomUserDetails(customer);
        AppointmentResponseDto cancelled = appointmentService.cancelAppointment(102L, actor);

        assertEquals(AppointmentStatus.CANCELLED, cancelled.getStatus());
        ArgumentCaptor<AppointmentSmsEvent> captor = ArgumentCaptor.forClass(AppointmentSmsEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertEquals(AppointmentSmsEvent.EventType.CANCELLATION, captor.getValue().eventType());
        assertEquals("T9-20261213-WXYZ", captor.getValue().bookingReference());
    }
}
