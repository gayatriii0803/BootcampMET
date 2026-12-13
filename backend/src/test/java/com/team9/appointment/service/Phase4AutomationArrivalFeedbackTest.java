package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.intelligence.ArrivalEstimateDto;
import com.team9.appointment.dto.intelligence.ArrivalEstimateRequest;
import com.team9.appointment.dto.intelligence.FeedbackIntelligenceDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderReview;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.NotificationRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class Phase4AutomationArrivalFeedbackTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private NotificationService notificationService;
    @Mock private SmsNotificationService smsNotificationService;
    @Mock private EmailNotificationService emailNotificationService;
    @Mock private ProviderReviewRepository reviewRepository;

    @Test
    void scheduledReminderDispatchesOncePerStageAndPreventsDuplicates() {
        AppointmentReminderSchedulerService scheduler = new AppointmentReminderSchedulerService(
                appointmentRepository, notificationRepository, notificationService,
                smsNotificationService, emailNotificationService
        );

        User cust = new User();
        cust.setId(5L);
        cust.setFullName("Rohan");
        cust.setEmail("rohan@test.com");
        cust.setPhone("9876543210");
        cust.setRole(Role.CUSTOMER);

        User pu = new User();
        pu.setId(6L);
        pu.setFullName("Dr. Sen");
        pu.setRole(Role.PROVIDER);

        Provider prov = new Provider();
        prov.setId(2L);
        prov.setUser(pu);

        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 14, 0);
        TimeSlot twoHourSlot = new TimeSlot();
        twoHourSlot.setSlotDate(now.toLocalDate());
        twoHourSlot.setStartTime(LocalTime.of(15, 30)); // 90 mins from now -> 2H window

        Appointment appt = new Appointment();
        appt.setId(99L);
        appt.setBookingReference("T9-REM-99");
        appt.setTokenNumber(4);
        appt.setCustomer(cust);
        appt.setProvider(prov);
        appt.setTimeSlot(twoHourSlot);

        when(appointmentRepository.findUpcomingBookedForReminder(any(), any())).thenReturn(List.of(appt));
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(5L)).thenReturn(Collections.emptyList());

        assertEquals(1, scheduler.dispatchUpcomingReminders(now));
        // Running immediately again must send 0 duplicates
        assertEquals(0, scheduler.dispatchUpcomingReminders(now));

        verify(notificationService, times(1))
                .sendNotification(eq(cust), any(), any(), eq(NotificationType.REMINDER), eq(99L));
    }

    @Test
    void arrivalAssistanceComputesHaversineEtaAndEnforcesOwnership() {
        ArrivalAssistanceService arrivalService = new ArrivalAssistanceService(appointmentRepository);

        User owner = new User();
        owner.setId(10L);
        owner.setRole(Role.CUSTOMER);
        User other = new User();
        other.setId(11L);
        other.setRole(Role.CUSTOMER);

        Branch branch = new Branch();
        branch.setName("Central Clinic");
        branch.setAddress("MG Road");
        branch.setCity("Bengaluru");
        branch.setLatitude(12.9716);
        branch.setLongitude(77.5946);

        Provider prov = new Provider();
        prov.setId(3L);
        prov.setBranch(branch);

        TimeSlot slot = new TimeSlot();
        slot.setSlotDate(LocalDate.now());
        slot.setStartTime(LocalTime.of(16, 0));

        Appointment appt = new Appointment();
        appt.setId(77L);
        appt.setBookingReference("T9-ARR-77");
        appt.setCustomer(owner);
        appt.setProvider(prov);
        appt.setTimeSlot(slot);

        when(appointmentRepository.findByIdWithDetails(77L)).thenReturn(Optional.of(appt));

        ArrivalEstimateRequest req = new ArrivalEstimateRequest();
        req.setAppointmentId(77L);
        req.setOriginLat(12.9352);
        req.setOriginLng(77.6245);

        assertThrows(AccessDeniedException.class,
                () -> arrivalService.estimateArrival(req, new CustomUserDetails(other)));

        ArrivalEstimateDto dto = arrivalService.estimateArrival(req, new CustomUserDetails(owner));
        assertEquals("HAVERSINE_GPS", dto.getEstimationMethod());
        assertTrue(dto.getDistanceKm() > 3.0);
        assertTrue(dto.getEstimatedTravelMinutes() >= 8);
        assertNotNull(dto.getDirectionsUrl());
        assertTrue(dto.getDirectionsUrl().contains("google.com/maps/dir"));
    }

    @Test
    void feedbackIntelligenceAggregatesSentimentComplaintsStrengthsAndTrends() {
        FeedbackIntelligenceService feedbackService = new FeedbackIntelligenceService(reviewRepository);

        User pu = new User();
        pu.setFullName("Dr. Meera");
        Provider prov = new Provider();
        prov.setId(4L);
        prov.setUser(pu);
        prov.setSpecialization("Dermatology");

        ProviderReview r1 = new ProviderReview();
        r1.setId(1L);
        r1.setProvider(prov);
        r1.setRating(5);
        r1.setComment("Doctor explained everything clearly and staff was polite!");
        r1.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));

        ProviderReview r2 = new ProviderReview();
        r2.setId(2L);
        r2.setProvider(prov);
        r2.setRating(2);
        r2.setComment("Very long waiting time and queue delay at reception.");
        r2.setCreatedAt(LocalDateTime.of(2026, 12, 5, 11, 0));

        when(reviewRepository.findAllWithDetails()).thenReturn(List.of(r1, r2));

        FeedbackIntelligenceDto intel = feedbackService.analyzeFeedback(null);
        assertEquals(2, intel.getTotalReviews());
        assertEquals(50.0, intel.getPositivePercentage());
        assertEquals(50.0, intel.getNegativePercentage());
        assertEquals("Waiting Time", intel.getCommonComplaints().get(0).getCategory());
        assertTrue(intel.getMostAppreciatedServices().stream()
                .anyMatch(s -> s.getCategory().equals("Provider Communication")));
        assertEquals(1, intel.getProviderSummaries().size());
        assertEquals("2026-12", intel.getMonthlyTrends().get(0).getMonth());
    }
}
