package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class EmailNotificationServiceTest {

    @Test
    void sendAppointmentEmail_sendsBookingAndCancellationAndDeduplicates() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        EmailNotificationService service = new EmailNotificationService(
                true,
                "team9@gmail.com",
                "app-password",
                mailSender
        );

        AppointmentSmsEvent bookingEvent = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                21L,
                "T9-20261215-MAIL",
                "Aarav Sharma",
                "9876543210",
                "Dr. Priya Nair",
                LocalDate.of(2026, 12, 15),
                LocalTime.of(10, 30),
                "aarav@gmail.com",
                3
        );

        assertTrue(service.sendAppointmentEmail(bookingEvent));
        // Duplicate booking event should be skipped
        assertFalse(service.sendAppointmentEmail(bookingEvent));

        ArgumentCaptor<SimpleMailMessage> msgCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(msgCaptor.capture());

        SimpleMailMessage sent = msgCaptor.getValue();
        assertEquals("aarav@gmail.com", sent.getTo()[0]);
        assertTrue(sent.getSubject().contains("Confirmed"));
        assertTrue(sent.getText().contains("Aarav Sharma"));
        assertTrue(sent.getText().contains("Dr. Priya Nair"));
        assertTrue(sent.getText().contains("Queue Token: #3"));

        AppointmentSmsEvent cancelEvent = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.CANCELLATION,
                21L,
                "T9-20261215-MAIL",
                "Aarav Sharma",
                "9876543210",
                "Dr. Priya Nair",
                LocalDate.of(2026, 12, 15),
                LocalTime.of(10, 30),
                "aarav@gmail.com",
                3
        );
        assertTrue(service.sendAppointmentEmail(cancelEvent));
        verify(mailSender, times(2)).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendAppointmentEmail_handlesSmtpFailureGracefully() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        doThrow(new MailSendException("SMTP connection refused"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        EmailNotificationService service = new EmailNotificationService(
                true,
                "team9@gmail.com",
                "app-password",
                mailSender
        );

        AppointmentSmsEvent event = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                22L,
                "T9-20261215-FAIL",
                "Aarav Sharma",
                "9876543210",
                "Dr. Priya Nair",
                LocalDate.of(2026, 12, 15),
                LocalTime.of(11, 0),
                "aarav@gmail.com",
                4
        );

        assertFalse(service.sendAppointmentEmail(event));
    }
}
