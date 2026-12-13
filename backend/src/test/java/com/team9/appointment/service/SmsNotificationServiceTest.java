package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.Role;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SmsNotificationServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void sendAppointmentSms_sendsOnceAndDeduplicates() throws Exception {
        HttpClient mockClient = mock(HttpClient.class);
        HttpResponse<String> okResponse = mock(HttpResponse.class);
        when(okResponse.statusCode()).thenReturn(201);
        when(mockClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(okResponse);

        SmsNotificationService service = new SmsNotificationService(
                true, "+91", "AC_TEST_SID", "TEST_AUTH_TOKEN", "+15005550006", mockClient
        );

        AppointmentSmsEvent bookingEvent = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                10L,
                "T9-20261215-ABCD",
                "Aarav Sharma",
                "9876543210",
                "Dr. Priya Nair",
                LocalDate.of(2026, 12, 15),
                LocalTime.of(10, 30)
        );

        assertTrue(service.sendAppointmentSms(bookingEvent));
        // Second call for the same booking event should be deduplicated
        assertFalse(service.sendAppointmentSms(bookingEvent));
        verify(mockClient, times(1)).send(any(HttpRequest.class), any());

        String bookingMsg = service.buildMessage(bookingEvent);
        assertTrue(bookingMsg.contains("Aarav Sharma"));
        assertTrue(bookingMsg.contains("Dr. Priya Nair"));
        assertTrue(bookingMsg.contains("2026-12-15"));
        assertTrue(bookingMsg.contains("10:30"));
        assertTrue(bookingMsg.contains("successfully booked"));

        AppointmentSmsEvent cancelEvent = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.CANCELLATION,
                10L,
                "T9-20261215-ABCD",
                "Aarav Sharma",
                "9876543210",
                "Dr. Priya Nair",
                LocalDate.of(2026, 12, 15),
                LocalTime.of(10, 30)
        );
        assertTrue(service.sendAppointmentSms(cancelEvent));
        assertTrue(service.buildMessage(cancelEvent).contains("successfully cancelled"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendAppointmentSms_handlesGatewayFailureGracefully() throws Exception {
        HttpClient mockClient = mock(HttpClient.class);
        when(mockClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("Network timeout"));

        SmsNotificationService service = new SmsNotificationService(
                true, "+91", "AC_TEST_SID", "TEST_AUTH_TOKEN", "+15005550006", mockClient
        );

        AppointmentSmsEvent event = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                99L,
                "T9-20261215-FAIL",
                "Aarav Sharma",
                "9876543210",
                "Dr. Priya Nair",
                LocalDate.of(2026, 12, 15),
                LocalTime.of(11, 0)
        );

        assertFalse(service.sendAppointmentSms(event));
        assertEquals("+919876543210", service.normalizePhone("9876543210"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendRegistrationSms_usesTextbeeWhenConfiguredAndDeduplicates() throws Exception {
        HttpClient mockClient = mock(HttpClient.class);
        HttpResponse<String> okResponse = mock(HttpResponse.class);
        when(okResponse.statusCode()).thenReturn(201);
        when(okResponse.body()).thenReturn("{\"data\":{\"success\":true}}");
        when(mockClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(okResponse);

        SmsNotificationService service = new SmsNotificationService(
                true, "+91", "", "", "", mockClient
        );
        service.configureFreeSmsGateways(
                "auto", "tb_test_key", "device_123", "https://api.textbee.dev/api/v1", "", ""
        );

        User user = new User();
        user.setId(55L);
        user.setFullName("Kavya Rao");
        user.setEmail("kavya@example.com");
        user.setPhone("9876501234");
        user.setRole(Role.CUSTOMER);
        user.setSmsNotificationsEnabled(true);

        assertTrue(service.sendRegistrationSms(user));
        assertFalse(service.sendRegistrationSms(user));

        ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(mockClient, times(1)).send(requestCaptor.capture(), any(HttpResponse.BodyHandler.class));
        assertEquals("https://api.textbee.dev/api/v1/gateway/devices/device_123/send-sms",
                requestCaptor.getValue().uri().toString());
        assertEquals("tb_test_key", requestCaptor.getValue().headers().firstValue("x-api-key").orElse(""));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendRegistrationSms_respectsTextbeltJsonSuccessFlag() throws Exception {
        HttpClient mockClient = mock(HttpClient.class);
        HttpResponse<String> okJson = mock(HttpResponse.class);
        when(okJson.statusCode()).thenReturn(200);
        when(okJson.body()).thenReturn("{\"success\":true,\"quotaRemaining\":0}");

        HttpResponse<String> quotaExceededJson = mock(HttpResponse.class);
        when(quotaExceededJson.statusCode()).thenReturn(200);
        when(quotaExceededJson.body()).thenReturn("{\"success\":false,\"error\":\"Only one test text message is allowed per day\"}");

        when(mockClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(okJson)
                .thenReturn(quotaExceededJson);

        SmsNotificationService service = new SmsNotificationService(
                true, "+91", "", "", "", mockClient
        );
        service.configureFreeSmsGateways(
                "textbelt", "", "", "", "textbelt", "https://textbelt.com/text"
        );

        User firstUser = new User();
        firstUser.setId(101L);
        firstUser.setFullName("Rohan Das");
        firstUser.setEmail("rohan@example.com");
        firstUser.setPhone("9811122233");
        firstUser.setRole(Role.CUSTOMER);

        User secondUser = new User();
        secondUser.setId(102L);
        secondUser.setFullName("Neha Sen");
        secondUser.setEmail("neha@example.com");
        secondUser.setPhone("9811122244");
        secondUser.setRole(Role.CUSTOMER);

        assertTrue(service.sendRegistrationSms(firstUser));
        assertFalse(service.sendRegistrationSms(secondUser));
    }
}
