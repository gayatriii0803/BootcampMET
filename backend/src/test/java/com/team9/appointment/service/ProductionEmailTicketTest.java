package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.repository.AppointmentRepository;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;

class ProductionEmailTicketTest {

    @Test
    void sendsHtmlBookingTicketWithPdfAttachmentViaMimeMailSender() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage mimeMsg = new MimeMessage(Session.getDefaultInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMsg);

        AppointmentRepository apptRepo = mock(AppointmentRepository.class);
        AppointmentService apptService = mock(AppointmentService.class);
        PdfReceiptService pdfService = new PdfReceiptService();

        User cust = new User();
        cust.setId(5L);
        cust.setFullName("Aarav Sharma");
        cust.setEmail("aarav@gmail.com");
        cust.setRole(Role.CUSTOMER);

        User provUser = new User();
        provUser.setFullName("Dr. Priya Nair");
        Provider prov = new Provider();
        prov.setId(2L);
        prov.setUser(provUser);
        prov.setSpecialization("Cardiology");
        prov.setDepartmentOrCategory("Cardiology");

        TimeSlot slot = new TimeSlot();
        slot.setSlotDate(LocalDate.of(2026, 12, 20));
        slot.setStartTime(LocalTime.of(10, 30));
        slot.setEndTime(LocalTime.of(11, 0));

        Appointment appt = new Appointment();
        appt.setId(101L);
        appt.setBookingReference("T9-20261220-MAIL");
        appt.setTokenNumber(7);
        appt.setQrToken("secure-qr-101");
        appt.setStatus(AppointmentStatus.BOOKED);
        appt.setCustomer(cust);
        appt.setProvider(prov);
        appt.setTimeSlot(slot);

        AppointmentResponseDto dto = new AppointmentResponseDto();
        dto.setId(101L);
        dto.setBookingReference("T9-20261220-MAIL");
        dto.setTokenNumber(7);
        dto.setTokenCode("A007");
        dto.setQrToken("secure-qr-101");
        dto.setQrCodePayload("T9QR:secure-qr-101");
        dto.setStatus(AppointmentStatus.BOOKED);
        dto.setCustomerName("Aarav Sharma");
        dto.setCustomerEmail("aarav@gmail.com");
        dto.setProviderName("Dr. Priya Nair");
        dto.setSpecialization("Cardiology");
        dto.setDepartmentOrCategory("Cardiology");
        dto.setSlotDate(slot.getSlotDate());
        dto.setStartTime(slot.getStartTime());
        dto.setEndTime(slot.getEndTime());

        when(apptRepo.findByIdWithDetails(101L)).thenReturn(Optional.of(appt));
        when(apptService.toDto(appt)).thenReturn(dto);

        EmailNotificationService service = new EmailNotificationService(
                true, "noreply@queueflow.app", "smtp-secret", mailSender
        );
        service.setAttachmentHelpers(apptRepo, pdfService, apptService);

        AppointmentSmsEvent booking = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                101L,
                "T9-20261220-MAIL",
                "Aarav Sharma",
                "9876543210",
                "Dr. Priya Nair",
                slot.getSlotDate(),
                slot.getStartTime(),
                "aarav@gmail.com",
                7
        );

        assertTrue(service.sendAppointmentEmail(booking));
        verify(mailSender).send(any(MimeMessage.class));
        String html = service.buildHtmlTicketBody(booking);
        assertTrue(html.contains("A007"));
        assertTrue(html.contains("T9-20261220-MAIL"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsHtmlAndPdfTicketViaResendHttpsApiWhenConfigured() throws Exception {
        HttpClient httpClient = mock(HttpClient.class);
        HttpResponse<String> httpResp = mock(HttpResponse.class);
        when(httpResp.statusCode()).thenReturn(200);
        when(httpResp.body()).thenReturn("{\"id\":\"re_123\"}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResp);

        EmailNotificationService service = new EmailNotificationService(true, "", "", (JavaMailSender) null);
        service.configureProductionEmail("QueueFlow <tickets@queueflow.app>", "re_test_key", "https://api.resend.com/emails");
        service.setAttachmentHelpers(null, new PdfReceiptService(), null);
        service.setHttpClient(httpClient);

        Map<String, Object> status = service.getEmailConfigurationStatus();
        assertEquals("RESEND_API", status.get("activeDriver"));
        assertEquals(true, status.get("configured"));

        AppointmentResponseDto dto = new AppointmentResponseDto();
        dto.setId(202L);
        dto.setBookingReference("T9-RESEND-202");
        dto.setTokenNumber(12);
        dto.setTokenCode("A012");
        dto.setQrToken("qr-202");
        dto.setQrCodePayload("T9QR:qr-202");
        dto.setStatus(AppointmentStatus.BOOKED);
        dto.setCustomerName("Meera");
        dto.setCustomerEmail("meera@example.com");
        dto.setProviderName("Dr. Sen");
        dto.setSpecialization("Dental");
        dto.setDepartmentOrCategory("Dental");
        dto.setSlotDate(LocalDate.of(2026, 12, 22));
        dto.setStartTime(LocalTime.of(15, 0));
        dto.setEndTime(LocalTime.of(15, 30));

        assertTrue(service.resendBookingConfirmationTicket(dto));
        ArgumentCaptor<HttpRequest> reqCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(reqCaptor.capture(), any());
        assertEquals("https://api.resend.com/emails", reqCaptor.getValue().uri().toString());
        assertNotNull(reqCaptor.getValue().headers().firstValue("Authorization").orElse(null));
    }
}
