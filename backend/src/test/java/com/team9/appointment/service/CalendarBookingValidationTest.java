package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.appointment.CreateAppointmentRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderBreak;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.exception.BadRequestException;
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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class CalendarBookingValidationTest {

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
    void bookAppointment_rejectsPastDateHolidayAndBreakHours() {
        User provUser = new User();
        provUser.setId(2L);
        provUser.setFullName("Dr. Priya");
        provUser.setRole(Role.PROVIDER);
        provUser.setIsActive(true);

        Provider provider = new Provider();
        provider.setId(1L);
        provider.setUser(provUser);
        provider.setIsAvailable(true);
        provider.setWorkingDays("MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY");
        provider.setWorkStartTime(LocalTime.of(9, 0));
        provider.setWorkEndTime(LocalTime.of(18, 0));

        User customer = new User();
        customer.setId(5L);
        customer.setFullName("Aarav");
        customer.setRole(Role.CUSTOMER);
        customer.setIsActive(true);

        // 1. Past date rejected
        TimeSlot pastSlot = new TimeSlot();
        pastSlot.setId(10L);
        pastSlot.setProvider(provider);
        pastSlot.setSlotDate(LocalDate.now().minusDays(1));
        pastSlot.setStartTime(LocalTime.of(10, 0));
        pastSlot.setEndTime(LocalTime.of(10, 30));
        pastSlot.setMaxCapacity(1);
        pastSlot.setBookedCount(0);
        pastSlot.setStatus(SlotStatus.AVAILABLE);

        when(timeSlotRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(pastSlot));
        when(userRepository.findById(5L)).thenReturn(Optional.of(customer));

        CreateAppointmentRequest pastReq = new CreateAppointmentRequest();
        pastReq.setTimeSlotId(10L);
        assertThrows(BadRequestException.class, () -> appointmentService.bookAppointment(5L, pastReq));

        // 2. Holiday rejected
        LocalDate futureDate = LocalDate.now().plusDays(2);
        TimeSlot holidaySlot = new TimeSlot();
        holidaySlot.setId(11L);
        holidaySlot.setProvider(provider);
        holidaySlot.setSlotDate(futureDate);
        holidaySlot.setStartTime(LocalTime.of(10, 0));
        holidaySlot.setEndTime(LocalTime.of(10, 30));
        holidaySlot.setMaxCapacity(1);
        holidaySlot.setBookedCount(0);
        holidaySlot.setStatus(SlotStatus.AVAILABLE);

        when(timeSlotRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(holidaySlot));
        when(holidayRepository.existsByProviderIdAndHolidayDate(1L, futureDate)).thenReturn(true);

        CreateAppointmentRequest holidayReq = new CreateAppointmentRequest();
        holidayReq.setTimeSlotId(11L);
        assertThrows(ConflictException.class, () -> appointmentService.bookAppointment(5L, holidayReq));

        // 3. Break hours rejected
        when(holidayRepository.existsByProviderIdAndHolidayDate(1L, futureDate)).thenReturn(false);
        ProviderBreak lunch = new ProviderBreak();
        lunch.setStartTime(LocalTime.of(13, 0));
        lunch.setEndTime(LocalTime.of(14, 0));
        holidaySlot.setStartTime(LocalTime.of(13, 0));
        holidaySlot.setEndTime(LocalTime.of(13, 30));
        when(breakRepository.findByProviderIdOrderByStartTimeAsc(1L)).thenReturn(List.of(lunch));

        assertThrows(ConflictException.class, () -> appointmentService.bookAppointment(5L, holidayReq));
    }

    @Test
    void rescheduleAppointment_releasesOldSlotAndLocksNewSlot() {
        User provUser = new User();
        provUser.setId(2L);
        provUser.setFullName("Dr. Priya");
        provUser.setRole(Role.PROVIDER);
        provUser.setIsActive(true);

        Provider provider = new Provider();
        provider.setId(1L);
        provider.setUser(provUser);
        provider.setIsAvailable(true);
        provider.setAvgServiceMinutes(15);
        provider.setWorkingDays("MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY");
        provider.setWorkStartTime(LocalTime.of(9, 0));
        provider.setWorkEndTime(LocalTime.of(18, 0));

        User customer = new User();
        customer.setId(5L);
        customer.setFullName("Aarav");
        customer.setEmail("aarav@example.com");
        customer.setPhone("9876543210");
        customer.setRole(Role.CUSTOMER);
        customer.setIsActive(true);

        LocalDate date1 = LocalDate.now().plusDays(1);
        LocalDate date2 = LocalDate.now().plusDays(2);

        TimeSlot oldSlot = new TimeSlot();
        oldSlot.setId(10L);
        oldSlot.setProvider(provider);
        oldSlot.setSlotDate(date1);
        oldSlot.setStartTime(LocalTime.of(10, 0));
        oldSlot.setEndTime(LocalTime.of(10, 30));
        oldSlot.setMaxCapacity(1);
        oldSlot.setBookedCount(1);
        oldSlot.setStatus(SlotStatus.FULL);

        TimeSlot newSlot = new TimeSlot();
        newSlot.setId(11L);
        newSlot.setProvider(provider);
        newSlot.setSlotDate(date2);
        newSlot.setStartTime(LocalTime.of(11, 0));
        newSlot.setEndTime(LocalTime.of(11, 30));
        newSlot.setMaxCapacity(2);
        newSlot.setBookedCount(0);
        newSlot.setStatus(SlotStatus.AVAILABLE);

        Appointment appt = new Appointment();
        appt.setId(200L);
        appt.setBookingReference("T9-RESCHED");
        appt.setCustomer(customer);
        appt.setProvider(provider);
        appt.setTimeSlot(oldSlot);
        appt.setTokenNumber(1);
        appt.setStatus(AppointmentStatus.BOOKED);

        when(appointmentRepository.findByIdWithDetails(200L)).thenReturn(Optional.of(appt));
        when(timeSlotRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(oldSlot));
        when(timeSlotRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(newSlot));
        when(appointmentRepository.existsCustomerTimeOverlapExcludingAppointment(
                eq(5L), eq(date2), any(), any(), anyList(), eq(200L))).thenReturn(false);
        when(appointmentRepository.findMaxTokenNumberForProviderAndDate(1L, date2)).thenReturn(2);
        when(timeSlotRepository.save(any(TimeSlot.class))).thenAnswer(inv -> inv.getArgument(0));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDto updated = appointmentService.rescheduleAppointment(
                200L, 11L, new CustomUserDetails(customer)
        );

        assertEquals(SlotStatus.AVAILABLE, oldSlot.getStatus());
        assertEquals(0, oldSlot.getBookedCount());
        assertEquals(1, newSlot.getBookedCount());
        assertEquals("A003", updated.getTokenCode());
        assertEquals(date2, updated.getSlotDate());
    }
}
