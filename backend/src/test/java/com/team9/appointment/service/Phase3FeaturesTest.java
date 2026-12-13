package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.chatbot.ChatbotConfirmRequest;
import com.team9.appointment.dto.chatbot.ChatbotResponseDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.dto.queue.CustomerQueueTrackingDto;
import com.team9.appointment.dto.slot.SlotRecommendationDto;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.QueuePriority;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.security.CustomUserDetails;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class Phase3FeaturesTest {

    @Mock private ProviderService providerService;
    @Mock private RecommendationService recommendationService;
    @Mock private AppointmentService appointmentService;
    @Mock private QueueService queueService;
    @Mock private AuditLogService auditLogService;

    @Test
    void pdfReceiptService_generatesValidPdfWithQrCode() {
        PdfReceiptService pdfService = new PdfReceiptService();

        AppointmentResponseDto appt = new AppointmentResponseDto();
        appt.setId(42L);
        appt.setBookingReference("T9-20261214-ABCD");
        appt.setTokenNumber(7);
        appt.setTokenCode("A007");
        appt.setQrToken("secure-qr-token-xyz");
        appt.setQrCodePayload("T9QR:secure-qr-token-xyz");
        appt.setStatus(AppointmentStatus.BOOKED);
        appt.setQueuePriority(QueuePriority.NORMAL);
        appt.setCustomerName("Aarav Sharma");
        appt.setCustomerEmail("aarav@gmail.com");
        appt.setProviderName("Dr. Priya Nair");
        appt.setSpecialization("Cardiology");
        appt.setDepartmentOrCategory("Cardiology");
        appt.setClinicOrLocation("Downtown Medical Branch");
        appt.setSlotDate(LocalDate.of(2026, 12, 14));
        appt.setStartTime(LocalTime.of(11, 0));
        appt.setEndTime(LocalTime.of(11, 30));

        byte[] pdfBytes = pdfService.generateReceiptPdf(appt);
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 1000);
        String header = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertEquals("%PDF-", header);
    }

    @Test
    void emailNotificationService_sendsRegistrationAndReminderEmails() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        EmailNotificationService emailService = new EmailNotificationService(
                true, "team9@gmail.com", "secret-pass", mailSender);

        User user = new User();
        user.setId(55L);
        user.setFullName("Riya Verma");
        user.setEmail("riya@example.com");
        user.setRole(Role.CUSTOMER);

        assertTrue(emailService.sendRegistrationConfirmationEmail(user));
        assertFalse(emailService.sendRegistrationConfirmationEmail(user)); // deduped

        AppointmentSmsEvent reminder = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.REMINDER,
                88L,
                "T9-20261214-REM",
                "Riya Verma",
                "9876543210",
                "Dr. Sharma",
                LocalDate.now().plusDays(1),
                LocalTime.of(10, 0),
                "riya@example.com",
                2
        );
        assertTrue(emailService.sendAppointmentEmail(reminder));
        verify(mailSender, org.mockito.Mockito.times(2)).send(any(SimpleMailMessage.class));
    }

    @Test
    void chatbotService_parsesVoiceBookingWithoutAutoBookingUntilConfirmed() {
        ChatbotService chatbot = new ChatbotService(
                providerService, recommendationService, appointmentService, queueService, auditLogService);

        ProviderResponseDto doc = new ProviderResponseDto();
        doc.setId(5L);
        doc.setFullName("Dr. Sharma");
        doc.setSpecialization("Cardiology");
        doc.setDepartmentOrCategory("Cardiology");
        doc.setIsAvailable(true);

        SlotRecommendationDto slot = new SlotRecommendationDto();
        slot.setSlotId(99L);
        slot.setProviderId(5L);
        slot.setProviderName("Dr. Sharma");
        slot.setSpecialization("Cardiology");
        slot.setDepartmentOrCategory("Cardiology");
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(11, 0));
        slot.setEndTime(LocalTime.of(11, 30));
        slot.setExplanation("Matches target date");

        CustomUserDetails customer = mock(CustomUserDetails.class);
        when(customer.getId()).thenReturn(101L);
        when(customer.getRole()).thenReturn(Role.CUSTOMER);

        when(providerService.searchProviders(null, null, false)).thenReturn(List.of(doc));
        when(recommendationService.getRecommendations(
                eq(LocalDate.now().plusDays(1)), eq(LocalTime.of(11, 0)), isNull(), eq(5L), eq(5)))
                .thenReturn(List.of(slot));

        ChatbotResponseDto response = chatbot.processMessage(
                "Book an appointment with Dr. Sharma tomorrow at 11 AM", "VOICE", customer);

        assertEquals("BOOK_APPOINTMENT", response.getDetectedIntent());
        assertTrue(response.isRequiresConfirmation());
        assertNotNull(response.getPendingAction());
        assertEquals("BOOK", response.getPendingAction().getActionType());
        assertEquals(99L, response.getPendingAction().getSlotId());
        verify(appointmentService, never()).bookAppointment(any(), any());

        // Now confirm explicitly
        AppointmentResponseDto booked = new AppointmentResponseDto();
        booked.setId(500L);
        booked.setBookingReference("T9-CONFIRMED");
        booked.setStatus(AppointmentStatus.BOOKED);
        when(appointmentService.bookAppointment(eq(101L), any())).thenReturn(booked);

        ChatbotConfirmRequest confirm = new ChatbotConfirmRequest();
        confirm.setActionType("BOOK");
        confirm.setSlotId(99L);

        AppointmentResponseDto confirmed = chatbot.executeConfirmedAction(confirm, customer);
        assertEquals("T9-CONFIRMED", confirmed.getBookingReference());
        verify(auditLogService).log(
                eq(customer), eq("CHATBOT_BOOKING_CONFIRMED"), eq("APPOINTMENT"), eq(500L), eq("T9-CONFIRMED"), any());
    }

    @Test
    void chatbotService_returnsAuthenticatedCustomerQueueStatusOnly() {
        ChatbotService chatbot = new ChatbotService(
                providerService, recommendationService, appointmentService, queueService, auditLogService);

        CustomerQueueTrackingDto track = new CustomerQueueTrackingDto();
        track.setTokenCode("A004");
        track.setProviderName("Dr. Sharma");
        track.setStatus(AppointmentStatus.WAITING);
        track.setQueuePosition(2);
        track.setPeopleAhead(1);
        track.setEstimatedWaitMinutes(15);
        track.setCurrentlyServingTokenCode("A003");

        CustomUserDetails customer = mock(CustomUserDetails.class);
        when(customer.getId()).thenReturn(101L);
        when(customer.getRole()).thenReturn(Role.CUSTOMER);
        when(providerService.searchProviders(null, null, false)).thenReturn(List.of());
        when(queueService.getCustomerQueueTracking(101L)).thenReturn(List.of(track));

        ChatbotResponseDto resp = chatbot.processMessage("What is my queue position?", "TEXT", customer);

        assertEquals("QUEUE_STATUS", resp.getDetectedIntent());
        assertTrue(resp.getReply().contains("A004"));
        assertTrue(resp.getReply().contains("15 minutes"));
        verify(queueService).getCustomerQueueTracking(101L);
    }
}
