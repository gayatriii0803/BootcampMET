package com.team9.appointment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.User;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SmsNotificationService {

    private static final Logger log = LoggerFactory.getLogger(SmsNotificationService.class);
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final boolean smsEnabled;
    private final String defaultCountryCode;
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Set<String> sentEventKeys = ConcurrentHashMap.newKeySet();

    private String smsProvider = "auto";
    private String textbeeApiKey = "";
    private String textbeeDeviceId = "";
    private String textbeeApiUrl = "https://api.textbee.dev/api/v1";
    private String textbeltApiKey = "";
    private String textbeltApiUrl = "https://textbelt.com/text";

    @Autowired
    public SmsNotificationService(
            @Value("${app.sms.enabled:true}") boolean smsEnabled,
            @Value("${app.sms.default-country-code:+91}") String defaultCountryCode,
            @Value("${app.sms.twilio.account-sid:}") String accountSid,
            @Value("${app.sms.twilio.auth-token:}") String authToken,
            @Value("${app.sms.twilio.from-number:}") String fromNumber
    ) {
        this(
                smsEnabled,
                defaultCountryCode,
                accountSid,
                authToken,
                fromNumber,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
        );
    }

    public SmsNotificationService(
            boolean smsEnabled,
            String defaultCountryCode,
            String accountSid,
            String authToken,
            String fromNumber,
            HttpClient httpClient
    ) {
        this.smsEnabled = smsEnabled;
        this.defaultCountryCode = defaultCountryCode;
        this.accountSid = accountSid != null ? accountSid.trim() : "";
        this.authToken = authToken != null ? authToken.trim() : "";
        this.fromNumber = fromNumber != null ? fromNumber.trim() : "";
        this.httpClient = httpClient;
    }

    @Autowired(required = false)
    public void configureFreeSmsGateways(
            @Value("${app.sms.provider:auto}") String smsProvider,
            @Value("${app.sms.textbee.api-key:}") String textbeeApiKey,
            @Value("${app.sms.textbee.device-id:}") String textbeeDeviceId,
            @Value("${app.sms.textbee.api-url:https://api.textbee.dev/api/v1}") String textbeeApiUrl,
            @Value("${app.sms.textbelt.api-key:}") String textbeltApiKey,
            @Value("${app.sms.textbelt.api-url:https://textbelt.com/text}") String textbeltApiUrl
    ) {
        this.smsProvider = smsProvider != null && !smsProvider.isBlank() ? smsProvider.trim().toLowerCase(Locale.ROOT) : "auto";
        this.textbeeApiKey = textbeeApiKey != null ? textbeeApiKey.trim() : "";
        this.textbeeDeviceId = textbeeDeviceId != null ? textbeeDeviceId.trim() : "";
        this.textbeeApiUrl = textbeeApiUrl != null && !textbeeApiUrl.isBlank()
                ? textbeeApiUrl.trim()
                : "https://api.textbee.dev/api/v1";
        this.textbeltApiKey = textbeltApiKey != null ? textbeltApiKey.trim() : "";
        this.textbeltApiUrl = textbeltApiUrl != null && !textbeltApiUrl.isBlank()
                ? textbeltApiUrl.trim()
                : "https://textbelt.com/text";
    }

    public boolean sendRegistrationSms(User user) {
        if (user == null || user.getId() == null) {
            return false;
        }
        if (Boolean.FALSE.equals(user.getSmsNotificationsEnabled())) {
            log.info("User {} opted out of SMS notifications; skipping registration SMS", user.getEmail());
            return false;
        }
        String safeName = user.getFullName() != null && !user.getFullName().isBlank()
                ? user.getFullName().trim()
                : "there";
        String roleLabel = user.getRole() != null ? user.getRole().name().toLowerCase(Locale.ROOT) : "customer";
        String body = String.format(
                "Welcome to QueueFlow, %s! Your %s account (%s) is registered. Sign in anytime to book appointments & track live queues.",
                safeName,
                roleLabel,
                user.getEmail()
        );
        return dispatchSms("REG_SMS:" + user.getId(), "REGISTRATION:" + user.getId(), user.getPhone(), body);
    }

    public boolean sendPasswordResetSms(User user, String otpCode) {
        if (user == null || user.getId() == null || otpCode == null || otpCode.isBlank()) {
            return false;
        }
        if (Boolean.FALSE.equals(user.getSmsNotificationsEnabled())) {
            return false;
        }
        String body = String.format(
                "QueueFlow Password Reset Code: %s. Valid for 15 minutes. Do not share this code with anyone.",
                otpCode.trim()
        );
        return dispatchSms(null, "PASSWORD_RESET:" + user.getId(), user.getPhone(), body);
    }

    public boolean sendAppointmentSms(AppointmentSmsEvent event) {
        if (event == null || event.appointmentId() == null) {
            return false;
        }
        return sendAppointmentSmsWithDedupKey(event, event.eventType().name() + ":" + event.appointmentId());
    }

    public boolean sendAppointmentSmsWithDedupKey(AppointmentSmsEvent event, String dedupKey) {
        if (event == null || event.appointmentId() == null || dedupKey == null) {
            return false;
        }
        String messageBody = buildMessage(event);
        return dispatchSms(dedupKey, dedupKey, event.customerPhone(), messageBody);
    }

    private boolean dispatchSms(String dedupKey, String logTag, String rawPhone, String messageBody) {
        if (dedupKey != null && !sentEventKeys.add(dedupKey)) {
            log.debug("Skipping duplicate SMS for {}", logTag);
            return false;
        }

        if (!smsEnabled) {
            log.info("SMS notifications are disabled (app.sms.enabled=false); skipped {}", logTag);
            return false;
        }

        String toPhone = normalizePhone(rawPhone);
        if (toPhone == null) {
            log.warn("No valid mobile number on user profile ({}); SMS skipped", logTag);
            return false;
        }

        String activeProvider = resolveActiveProvider();
        if ("none".equals(activeProvider)) {
            log.info("SMS provider explicitly set to none; skipped {}", logTag);
            return false;
        }
        if (activeProvider == null) {
            log.warn("No SMS gateway configured (set TEXTBEE_API_KEY + TEXTBEE_DEVICE_ID for free SIM SMS, "
                            + "TEXTBELT_API_KEY=textbelt for 1 free demo SMS/day, or TWILIO_*). Would send SMS for {} to {}.",
                    logTag, toPhone);
            return false;
        }

        return switch (activeProvider) {
            case "twilio" -> sendViaTwilio(logTag, toPhone, messageBody);
            case "textbee" -> sendViaTextbee(logTag, toPhone, messageBody);
            case "textbelt" -> sendViaTextbelt(logTag, toPhone, messageBody);
            default -> false;
        };
    }

    private boolean sendViaTwilio(String logTag, String toPhone, String messageBody) {
        try {
            String endpoint = "https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json";
            String formBody = "To=" + urlEncode(toPhone)
                    + "&From=" + urlEncode(fromNumber)
                    + "&Body=" + urlEncode(messageBody);

            String basicAuth = Base64.getEncoder()
                    .encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + basicAuth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("SMS sent via Twilio for {} to {}", logTag, toPhone);
                return true;
            }
            log.error("Twilio returned HTTP {} for {}: {}", response.statusCode(), logTag, response.body());
            return false;
        } catch (Exception ex) {
            log.error("Failed to deliver Twilio SMS for {} to {}: {}", logTag, toPhone, ex.getMessage());
            return false;
        }
    }

    private boolean sendViaTextbee(String logTag, String toPhone, String messageBody) {
        try {
            String base = textbeeApiUrl.endsWith("/")
                    ? textbeeApiUrl.substring(0, textbeeApiUrl.length() - 1)
                    : textbeeApiUrl;
            String endpoint = base + "/gateway/devices/" + urlEncode(textbeeDeviceId) + "/send-sms";
            String jsonBody = objectMapper.writeValueAsString(Map.of(
                    "recipients", List.of(toPhone),
                    "message", messageBody
            ));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(15))
                    .header("x-api-key", textbeeApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("SMS queued via TextBee for {} to {}", logTag, toPhone);
                return true;
            }
            log.error("TextBee returned HTTP {} for {}: {}", response.statusCode(), logTag, response.body());
            return false;
        } catch (Exception ex) {
            log.error("Failed to deliver TextBee SMS for {} to {}: {}", logTag, toPhone, ex.getMessage());
            return false;
        }
    }

    private boolean sendViaTextbelt(String logTag, String toPhone, String messageBody) {
        try {
            String formBody = "phone=" + urlEncode(toPhone)
                    + "&message=" + urlEncode(messageBody)
                    + "&key=" + urlEncode(textbeltApiKey);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(textbeltApiUrl))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                String respBody = response.body();
                if (respBody != null && !respBody.isBlank()) {
                    JsonNode root = objectMapper.readTree(respBody);
                    if (root.path("success").asBoolean(false)) {
                        log.info("SMS sent via Textbelt for {} to {} (quotaRemaining={})",
                                logTag, toPhone, root.path("quotaRemaining").asText("?"));
                        return true;
                    }
                    log.error("Textbelt rejected SMS for {}: {}", logTag, root.path("error").asText(respBody));
                    return false;
                }
                log.error("Textbelt returned empty response body for {}", logTag);
                return false;
            }
            log.error("Textbelt returned HTTP {} for {}: {}", response.statusCode(), logTag, response.body());
            return false;
        } catch (Exception ex) {
            log.error("Failed to deliver Textbelt SMS for {} to {}: {}", logTag, toPhone, ex.getMessage());
            return false;
        }
    }

    public String buildMessage(AppointmentSmsEvent event) {
        String formattedTime = event.startTime() != null ? event.startTime().format(TIME_FORMATTER) : "";
        String formattedDate = event.slotDate() != null ? event.slotDate().toString() : "";
        String tokenLabel = event.tokenNumber() != null ? String.format("A%03d", event.tokenNumber()) : "-";

        return switch (event.eventType()) {
            case BOOKING -> String.format(
                    "Hello %s, your appointment with %s (Ref: %s, Token: %s) has been successfully booked for %s at %s. Thank you!",
                    event.customerName(),
                    event.providerName(),
                    event.bookingReference(),
                    tokenLabel,
                    formattedDate,
                    formattedTime
            );
            case CHECK_IN -> String.format(
                    "Hello %s, check-in successful for %s (Ref: %s, Token: %s) on %s at %s. You are now in the live queue!",
                    event.customerName(),
                    event.providerName(),
                    event.bookingReference(),
                    tokenLabel,
                    formattedDate,
                    formattedTime
            );
            case APPROACHING -> String.format(
                    "Your appointment with %s (Token %s) is approaching! There are only %d people ahead of you. Please be ready.",
                    event.providerName(),
                    tokenLabel,
                    event.peopleAhead() != null ? event.peopleAhead() : 1
            );
            case SERVING -> String.format(
                    "Hello %s, Token %s is now being served by %s (Ref: %s). Please proceed to the counter.",
                    event.customerName(),
                    tokenLabel,
                    event.providerName(),
                    event.bookingReference()
            );
            case COMPLETED -> String.format(
                    "Hello %s, your appointment with %s (Ref: %s, Token %s) is completed. Thank you for visiting!",
                    event.customerName(),
                    event.providerName(),
                    event.bookingReference(),
                    tokenLabel
            );
            case REMINDER -> String.format(
                    "Reminder %s: You have an appointment with %s (Ref: %s, Token %s) scheduled for %s at %s.",
                    event.customerName(),
                    event.providerName(),
                    event.bookingReference(),
                    tokenLabel,
                    formattedDate,
                    formattedTime
            );
            case RESCHEDULE -> String.format(
                    "Hello %s, your appointment with %s (Ref: %s) has been rescheduled to %s at %s. Thank you!",
                    event.customerName(),
                    event.providerName(),
                    event.bookingReference(),
                    formattedDate,
                    formattedTime
            );
            case CANCELLATION -> String.format(
                    "Hello %s, your appointment with %s (Ref: %s) scheduled for %s at %s has been successfully cancelled.",
                    event.customerName(),
                    event.providerName(),
                    event.bookingReference(),
                    formattedDate,
                    formattedTime
            );
            case WAITLIST_OFFER -> String.format(
                    "Good news %s! A slot with %s opened on %s at %s (Ref: %s). Open the TEAM 9 portal to Accept or Reject before it expires!",
                    event.customerName(),
                    event.providerName(),
                    formattedDate,
                    formattedTime,
                    event.bookingReference()
            );
            case PROVIDER_LEAVE -> String.format(
                    "Important %s: %s is unavailable on %s (%s). Your booking %s has NOT been cancelled—please reschedule to another slot or provider in TEAM 9.",
                    event.customerName(),
                    event.providerName(),
                    formattedDate,
                    formattedTime,
                    event.bookingReference()
            );
            case PAYMENT_CONFIRMED -> String.format(
                    "Payment confirmed for %s (Ref: %s) with %s on %s at %s. Thank you!",
                    event.customerName(),
                    event.bookingReference(),
                    event.providerName(),
                    formattedDate,
                    formattedTime
            );
        };
    }

    public String normalizePhone(String rawPhone) {
        if (rawPhone == null) {
            return null;
        }
        String cleaned = rawPhone.replaceAll("[\\s\\-()]", "").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        if (cleaned.startsWith("+")) {
            return cleaned.length() >= 8 ? cleaned : null;
        }
        if (cleaned.matches("\\d{10}")) {
            String prefix = (defaultCountryCode != null && !defaultCountryCode.isBlank())
                    ? defaultCountryCode.trim()
                    : "+91";
            return prefix + cleaned;
        }
        if (cleaned.matches("\\d{11,15}")) {
            return "+" + cleaned;
        }
        return null;
    }

    private String resolveActiveProvider() {
        return switch (smsProvider) {
            case "none", "disabled" -> "none";
            case "twilio" -> isTwilioConfigured() ? "twilio" : null;
            case "textbee" -> isTextbeeConfigured() ? "textbee" : null;
            case "textbelt" -> isTextbeltConfigured() ? "textbelt" : null;
            default -> {
                if (isTwilioConfigured()) {
                    yield "twilio";
                }
                if (isTextbeeConfigured()) {
                    yield "textbee";
                }
                if (isTextbeltConfigured()) {
                    yield "textbelt";
                }
                yield null;
            }
        };
    }

    private boolean isTwilioConfigured() {
        return !accountSid.isEmpty() && !authToken.isEmpty() && !fromNumber.isEmpty();
    }

    private boolean isTextbeeConfigured() {
        return !textbeeApiKey.isEmpty() && !textbeeDeviceId.isEmpty();
    }

    private boolean isTextbeltConfigured() {
        return !textbeltApiKey.isEmpty();
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
