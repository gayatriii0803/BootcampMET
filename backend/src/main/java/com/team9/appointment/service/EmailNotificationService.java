package com.team9.appointment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.User;
import com.team9.appointment.repository.AppointmentRepository;
import jakarta.mail.internet.MimeMessage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final boolean mailEnabled;
    private final String fromEmail;
    private final String mailPassword;
    private final JavaMailSender mailSender;
    private final Set<String> sentEmailKeys = ConcurrentHashMap.newKeySet();

    private String customFromHeader = "";
    private String resendApiKey = "";
    private String resendApiUrl = "https://api.resend.com/emails";
    private HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private AppointmentRepository appointmentRepository;
    private PdfReceiptService pdfReceiptService;
    private AppointmentService appointmentService;

    @Autowired
    public EmailNotificationService(
            @Value("${app.mail.enabled:true}") boolean mailEnabled,
            @Value("${spring.mail.username:}") String fromEmail,
            @Value("${spring.mail.password:}") String mailPassword,
            ObjectProvider<JavaMailSender> mailSenderProvider
    ) {
        this(mailEnabled, fromEmail, mailPassword, mailSenderProvider.getIfAvailable());
    }

    public EmailNotificationService(
            boolean mailEnabled,
            String fromEmail,
            String mailPassword,
            JavaMailSender mailSender
    ) {
        this.mailEnabled = mailEnabled;
        this.fromEmail = fromEmail != null ? fromEmail.trim() : "";
        this.mailPassword = mailPassword != null ? mailPassword.trim() : "";
        this.mailSender = mailSender;
    }

    @Autowired(required = false)
    void configureProductionEmail(
            @Value("${app.mail.from:}") String customFromHeader,
            @Value("${app.mail.resend.api-key:}") String resendApiKey,
            @Value("${app.mail.resend.api-url:https://api.resend.com/emails}") String resendApiUrl
    ) {
        this.customFromHeader = customFromHeader != null ? customFromHeader.trim() : "";
        this.resendApiKey = resendApiKey != null ? resendApiKey.trim() : "";
        this.resendApiUrl = resendApiUrl != null && !resendApiUrl.isBlank()
                ? resendApiUrl.trim()
                : "https://api.resend.com/emails";
    }

    @Autowired(required = false)
    void setAttachmentHelpers(
            AppointmentRepository appointmentRepository,
            PdfReceiptService pdfReceiptService,
            AppointmentService appointmentService
    ) {
        this.appointmentRepository = appointmentRepository;
        this.pdfReceiptService = pdfReceiptService;
        this.appointmentService = appointmentService;
    }

    void setHttpClient(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    public boolean sendAppointmentEmail(AppointmentSmsEvent event) {
        if (event == null || event.appointmentId() == null) {
            return false;
        }
        return sendAppointmentEmailWithDedupKey(event, event.eventType().name() + ":" + event.appointmentId(), null);
    }

    public boolean sendAppointmentEmailWithDedupKey(
            AppointmentSmsEvent event,
            String dedupKey,
            String subjectOverride
    ) {
        if (event == null || event.appointmentId() == null || dedupKey == null) {
            return false;
        }
        if (!sentEmailKeys.add(dedupKey)) {
            log.debug("Skipping duplicate email for {}", dedupKey);
            return false;
        }

        if (!mailEnabled) {
            log.info("Email notifications are disabled (app.mail.enabled=false); skipped {}", dedupKey);
            return false;
        }

        String recipient = event.customerEmail() != null ? event.customerEmail().trim() : "";
        if (recipient.isEmpty()) {
            log.warn("No email address on user profile for {} ({}); email skipped",
                    event.customerName(), dedupKey);
            return false;
        }

        if (!isConfigured()) {
            log.warn("Email delivery is not configured (set RESEND_API_KEY + MAIL_FROM or MAIL_USERNAME + MAIL_PASSWORD). "
                    + "Would send {} email to {}.", event.eventType(), recipient);
            return false;
        }

        String subject = subjectOverride != null && !subjectOverride.isBlank() ? subjectOverride : buildSubject(event);
        String textBody = buildBody(event);
        String htmlBody = buildHtmlTicketBody(event);
        byte[] pdfAttachment = buildTicketPdfIfApplicable(event);
        String attachmentName = pdfAttachment != null
                ? "QueueFlow-Ticket-" + event.bookingReference() + ".pdf"
                : null;

        boolean sent = dispatchRichOrPlainEmail(recipient, subject, textBody, htmlBody, attachmentName, pdfAttachment, dedupKey);
        return sent;
    }

    public String buildSubject(AppointmentSmsEvent event) {
        return switch (event.eventType()) {
            case BOOKING -> "Appointment Confirmed (" + event.bookingReference() + ") - QueueFlow";
            case RESCHEDULE -> "Appointment Rescheduled (" + event.bookingReference() + ") - QueueFlow";
            case CHECK_IN -> "Check-In Confirmed (" + event.bookingReference() + ") - QueueFlow";
            case APPROACHING -> "Your Turn Is Approaching (" + event.bookingReference() + ") - QueueFlow";
            case SERVING -> "Now Serving Your Token (" + event.bookingReference() + ") - QueueFlow";
            case COMPLETED -> "Appointment Completed (" + event.bookingReference() + ") - QueueFlow";
            case REMINDER -> "Appointment Reminder (" + event.bookingReference() + ") - QueueFlow";
            case CANCELLATION -> "Appointment Cancelled (" + event.bookingReference() + ") - QueueFlow";
            case WAITLIST_OFFER -> "Waitlist Slot Available! Claim Now (" + event.bookingReference() + ") - QueueFlow";
            case PROVIDER_LEAVE -> "Schedule Notice: Provider Unavailable (" + event.bookingReference() + ") - QueueFlow";
            case PAYMENT_CONFIRMED -> "Payment Receipt Confirmed (" + event.bookingReference() + ") - QueueFlow";
        };
    }

    public String buildBody(AppointmentSmsEvent event) {
        String formattedTime = event.startTime() != null ? event.startTime().format(TIME_FORMATTER) : "";
        String formattedDate = event.slotDate() != null ? event.slotDate().toString() : "";
        String tokenCode = event.tokenNumber() != null
                ? "#" + event.tokenNumber() + " (Token " + String.format("A%03d", event.tokenNumber()) + ")"
                : "";
        String tokenLine = tokenCode.isEmpty() ? "" : "\nQueue Token: " + tokenCode;

        return switch (event.eventType()) {
            case BOOKING, RESCHEDULE -> {
                String heading = event.eventType() == AppointmentSmsEvent.EventType.RESCHEDULE
                        ? "Your appointment has been rescheduled to a new slot:"
                        : "Your appointment has been successfully booked!";
                yield String.format(
                        "Hello %s,%n%n"
                                + "%s%n%n"
                                + "Provider: %s%n"
                                + "Date: %s%n"
                                + "Time: %s%n"
                                + "Booking Reference: %s%s%n%n"
                                + "Thank you for using QueueFlow Smart Appointment & Queue Management.",
                        event.customerName(),
                        heading,
                        event.providerName(),
                        formattedDate,
                        formattedTime,
                        event.bookingReference(),
                        tokenLine
                );
            }
            case CHECK_IN -> String.format(
                    "Hello %s,%n%n"
                            + "QR check-in completed successfully! You are now in the active queue.%n%n"
                            + "Provider: %s%n"
                            + "Date: %s at %s%n"
                            + "Booking Reference: %s%s%n%n"
                            + "Track your live queue position inside the QueueFlow portal.",
                    event.customerName(),
                    event.providerName(),
                    formattedDate,
                    formattedTime,
                    event.bookingReference(),
                    tokenLine
            );
            case APPROACHING -> String.format(
                    "Hello %s,%n%n"
                            + "Your appointment with %s is approaching! There are only %d people ahead of you.%n"
                            + "Booking Reference: %s%s%n%n"
                            + "Please be ready near the service counter.",
                    event.customerName(),
                    event.providerName(),
                    event.peopleAhead() != null ? event.peopleAhead() : 1,
                    event.bookingReference(),
                    tokenLine
            );
            case SERVING -> String.format(
                    "Hello %s,%n%n"
                            + "It is your turn now! %s is ready to serve you.%n"
                            + "Booking Reference: %s%s%n%n"
                            + "Please proceed to the service counter immediately.",
                    event.customerName(),
                    event.providerName(),
                    event.bookingReference(),
                    tokenLine
            );
            case COMPLETED -> String.format(
                    "Hello %s,%n%n"
                            + "Your appointment with %s (Ref: %s) on %s has been completed.%n%n"
                            + "Thank you for visiting! You can rate your visit anytime in My Appointments.",
                    event.customerName(),
                    event.providerName(),
                    event.bookingReference(),
                    formattedDate
            );
            case REMINDER -> String.format(
                    "Hello %s,%n%n"
                            + "This is a friendly reminder for your upcoming appointment:%n%n"
                            + "Provider: %s%n"
                            + "Date: %s%n"
                            + "Time: %s%n"
                            + "Booking Reference: %s%s%n%n"
                            + "Please arrive 10 minutes early and present your QR pass at check-in.",
                    event.customerName(),
                    event.providerName(),
                    formattedDate,
                    formattedTime,
                    event.bookingReference(),
                    tokenLine
            );
            case CANCELLATION -> String.format(
                    "Hello %s,%n%n"
                            + "Your appointment scheduled for %s at %s with %s (Ref: %s) has been successfully cancelled.%n%n"
                            + "If needed, you can book another slot anytime in the QueueFlow portal.",
                    event.customerName(),
                    formattedDate,
                    formattedTime,
                    event.providerName(),
                    event.bookingReference()
            );
            case WAITLIST_OFFER -> String.format(
                    "Hello %s,%n%n"
                            + "Great news! A slot has opened for you with %s on %s at %s.%n"
                            + "Offer Reference: %s%n%n"
                            + "Please log in to the QueueFlow portal (Notifications & Waitlist) to Accept or Reject this offer before the timer expires.",
                    event.customerName(),
                    event.providerName(),
                    formattedDate,
                    formattedTime,
                    event.bookingReference()
            );
            case PROVIDER_LEAVE -> String.format(
                    "Hello %s,%n%n"
                            + "%s has declared leave/unavailability affecting your upcoming appointment on %s at %s (Ref: %s).%n"
                            + "Your appointment has NOT been automatically cancelled. Log in to My Appointments to review suggested alternative providers or reschedule your visit.",
                    event.customerName(),
                    event.providerName(),
                    formattedDate,
                    formattedTime,
                    event.bookingReference()
            );
            case PAYMENT_CONFIRMED -> String.format(
                    "Hello %s,%n%n"
                            + "Your payment for booking %s with %s on %s at %s has been verified and confirmed.%n"
                            + "You can download your PDF Receipt anytime from My Appointments.",
                    event.customerName(),
                    event.bookingReference(),
                    event.providerName(),
                    formattedDate,
                    formattedTime
            );
        };
    }

    public boolean sendRegistrationConfirmationEmail(User user) {
        if (user == null || user.getId() == null) {
            return false;
        }
        String dedupKey = "REGISTRATION:" + user.getId();
        if (!sentEmailKeys.add(dedupKey)) {
            return false;
        }
        if (!mailEnabled || user.getEmail() == null || user.getEmail().isBlank() || !isConfigured()) {
            log.info("Registration email skipped or mail not configured for {}", user.getEmail());
            return false;
        }
        try {
            return dispatchRichOrPlainEmail(
                    user.getEmail().trim(),
                    "Welcome to QueueFlow Smart Appointment & Queue Management!",
                    String.format(
                            "Hello %s,%n%n"
                                    + "Your QueueFlow (%s) account has been successfully registered.%n%n"
                                    + "You can now sign in with your email and password to browse service providers, "
                                    + "book slots, download PDF/QR passes, and track live queues.%n%n"
                                    + "Thank you for joining QueueFlow.",
                            user.getFullName(),
                            user.getRole() != null ? user.getRole().name() : "CUSTOMER"
                    ),
                    null,
                    null,
                    null,
                    dedupKey
            );
        } catch (Exception ex) {
            log.error("Failed to send registration email to {}: {}", user.getEmail(), ex.getMessage());
            return false;
        }
    }

    public boolean resendBookingConfirmationTicket(AppointmentResponseDto appt) {
        if (appt == null || appt.getCustomerEmail() == null || appt.getCustomerEmail().isBlank()) {
            return false;
        }
        if (!mailEnabled || !isConfigured()) {
            return false;
        }
        AppointmentSmsEvent event = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                appt.getId(),
                appt.getBookingReference(),
                appt.getCustomerName(),
                appt.getCustomerPhone(),
                appt.getProviderName(),
                appt.getSlotDate(),
                appt.getStartTime(),
                appt.getCustomerEmail(),
                appt.getTokenNumber()
        );
        byte[] pdfBytes = pdfReceiptService != null ? pdfReceiptService.generateReceiptPdf(appt) : null;
        return dispatchRichOrPlainEmail(
                appt.getCustomerEmail().trim(),
                buildSubject(event),
                buildBody(event),
                buildHtmlTicketBody(event),
                pdfBytes != null ? "QueueFlow-Ticket-" + appt.getBookingReference() + ".pdf" : null,
                pdfBytes,
                "RESEND_TICKET:" + appt.getId()
        );
    }

    public boolean sendTestEmail(String toEmail) {
        if (!mailEnabled || !isConfigured() || toEmail == null || toEmail.isBlank()) {
            return false;
        }
        String html = "<div style=\"font-family:Arial,sans-serif;max-width:560px;margin:auto;border:1px solid #e2e8f0;border-radius:12px;overflow:hidden\">"
                + "<div style=\"background:#0a76d8;color:#ffffff;padding:18px 22px\">"
                + "<h2 style=\"margin:0;font-size:18px\">QueueFlow Production Email Check</h2>"
                + "<p style=\"margin:4px 0 0;font-size:13px;opacity:.9\">Transactional ticket delivery verification</p></div>"
                + "<div style=\"padding:20px;color:#0f172a;font-size:14px;line-height:1.6\">"
                + "<p>Success! Your QueueFlow email gateway (<strong>" + resolveActiveDriver() + "</strong>) delivered this test message cleanly.</p>"
                + "<p>Customers booking appointments will automatically receive HTML booking tickets with PDF QR passes attached.</p>"
                + "</div></div>";
        return dispatchRichOrPlainEmail(
                toEmail.trim(),
                "QueueFlow Email Delivery Verified (" + resolveActiveDriver() + ")",
                "Success! Your QueueFlow email gateway (" + resolveActiveDriver() + ") is configured and delivering confirmation tickets.",
                html,
                null,
                null,
                "TEST_EMAIL"
        );
    }

    public boolean sendPasswordResetEmail(User user, String otpCode) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank() || otpCode == null) {
            return false;
        }
        if (!mailEnabled || !isConfigured()) {
            log.warn("Password reset email requested for {}, but email gateway is not configured.", user.getEmail());
            return false;
        }
        String text = String.format(
                "Hello %s,%n%n"
                        + "We received a request to reset your QueueFlow password.%n%n"
                        + "Your 6-digit verification code is: %s%n%n"
                        + "This code expires in 15 minutes. If you did not request a password reset, you can safely ignore this email.",
                user.getFullName(),
                otpCode
        );
        String html = "<div style=\"font-family:'Segoe UI',Arial,sans-serif;max-width:540px;margin:auto;border:1px solid #e2e8f0;border-radius:12px;overflow:hidden;background:#fff\">"
                + "<div style=\"background:#0a76d8;color:#fff;padding:18px 22px\">"
                + "<div style=\"font-size:12px;opacity:.9;text-transform:uppercase\">QueueFlow Security</div>"
                + "<h2 style=\"margin:4px 0 0;font-size:18px\">Password Reset Verification Code</h2></div>"
                + "<div style=\"padding:22px;color:#0f172a;font-size:14px;line-height:1.6\">"
                + "<p style=\"margin-top:0\">Hello <strong>" + esc(user.getFullName()) + "</strong>,</p>"
                + "<p>Enter the following 6-digit verification code on the login page to reset your password:</p>"
                + "<div style=\"text-align:center;margin:20px 0\">"
                + "<span style=\"display:inline-block;padding:12px 26px;font-size:26px;font-weight:800;letter-spacing:6px;background:#f0f7ff;color:#0a76d8;border:1px dashed #0a76d8;border-radius:10px\">"
                + esc(otpCode) + "</span></div>"
                + "<p style=\"font-size:12px;color:#64748b;margin-bottom:0\">This code expires in <strong>15 minutes</strong>. Never share it with anyone.</p>"
                + "</div></div>";
        return dispatchRichOrPlainEmail(
                user.getEmail().trim(),
                "QueueFlow Password Reset Code: " + otpCode,
                text,
                html,
                null,
                null,
                "PASSWORD_RESET:" + user.getId()
        );
    }

    public Map<String, Object> getEmailConfigurationStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("enabled", mailEnabled);
        status.put("configured", isConfigured());
        status.put("activeDriver", resolveActiveDriver());
        status.put("senderAddress", maskSender(resolveEffectiveFromAddress()));
        status.put("pdfTicketAttachmentEnabled", pdfReceiptService != null);
        return status;
    }

    public String buildHtmlTicketBody(AppointmentSmsEvent event) {
        String tokenStr = event.tokenNumber() != null ? String.format("A%03d", event.tokenNumber()) : "-";
        String dateStr = event.slotDate() != null ? event.slotDate().toString() : "-";
        String timeStr = event.startTime() != null ? event.startTime().format(TIME_FORMATTER) : "-";
        String badgeLabel = event.eventType().name().replace('_', ' ');
        String accent = event.eventType() == AppointmentSmsEvent.EventType.CANCELLATION ? "#dc2626" : "#0a76d8";
        return "<div style=\"font-family:'Segoe UI',Arial,sans-serif;max-width:600px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:14px;overflow:hidden\">"
                + "<div style=\"background:" + accent + ";color:#ffffff;padding:20px 24px\">"
                + "<div style=\"font-size:12px;letter-spacing:.08em;text-transform:uppercase;opacity:.9\">QueueFlow Digital Ticket</div>"
                + "<h1 style=\"margin:6px 0 0;font-size:20px\">" + esc(badgeLabel) + " — " + esc(event.bookingReference()) + "</h1>"
                + "</div>"
                + "<div style=\"padding:22px 24px;color:#0f172a;font-size:14px;line-height:1.6\">"
                + "<p style=\"margin-top:0\">Hello <strong>" + esc(event.customerName()) + "</strong>,</p>"
                + "<p style=\"white-space:pre-line\">" + esc(buildBody(event)) + "</p>"
                + "<table style=\"width:100%;border-collapse:collapse;margin:16px 0;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px\">"
                + "<tr><td style=\"padding:10px 14px;color:#64748b;font-size:12px\">QUEUE TOKEN</td>"
                + "<td style=\"padding:10px 14px;font-weight:700;font-size:16px;color:" + accent + "\">" + esc(tokenStr) + "</td></tr>"
                + "<tr><td style=\"padding:10px 14px;color:#64748b;font-size:12px\">BOOKING REF</td>"
                + "<td style=\"padding:10px 14px;font-weight:600\">" + esc(event.bookingReference()) + "</td></tr>"
                + "<tr><td style=\"padding:10px 14px;color:#64748b;font-size:12px\">PROVIDER</td>"
                + "<td style=\"padding:10px 14px;font-weight:600\">" + esc(event.providerName()) + "</td></tr>"
                + "<tr><td style=\"padding:10px 14px;color:#64748b;font-size:12px\">DATE &amp; TIME</td>"
                + "<td style=\"padding:10px 14px;font-weight:600\">" + esc(dateStr) + " at " + esc(timeStr) + "</td></tr>"
                + "</table>"
                + "<p style=\"font-size:12px;color:#64748b;margin-bottom:0\">Your QR Check-In PDF receipt is attached for booking/reschedule/payment confirmations. Present it at the reception or provider scanner.</p>"
                + "</div></div>";
    }

    private byte[] buildTicketPdfIfApplicable(AppointmentSmsEvent event) {
        if (pdfReceiptService == null || appointmentRepository == null || appointmentService == null) {
            return null;
        }
        if (event.eventType() != AppointmentSmsEvent.EventType.BOOKING
                && event.eventType() != AppointmentSmsEvent.EventType.RESCHEDULE
                && event.eventType() != AppointmentSmsEvent.EventType.PAYMENT_CONFIRMED) {
            return null;
        }
        try {
            return appointmentRepository.findByIdWithDetails(event.appointmentId())
                    .map(appointmentService::toDto)
                    .map(pdfReceiptService::generateReceiptPdf)
                    .orElse(null);
        } catch (Exception ex) {
            log.warn("Could not generate PDF ticket attachment for {}: {}", event.bookingReference(), ex.getMessage());
            return null;
        }
    }

    private boolean dispatchRichOrPlainEmail(
            String recipient,
            String subject,
            String textBody,
            String htmlBody,
            String attachmentFilename,
            byte[] attachmentBytes,
            String logKey
    ) {
        if (!resendApiKey.isEmpty()) {
            return sendViaResendApi(recipient, subject, textBody, htmlBody, attachmentFilename, attachmentBytes, logKey);
        }
        if (mailSender == null) {
            return false;
        }
        try {
            MimeMessage mimeMessage = (htmlBody != null) ? mailSender.createMimeMessage() : null;
            if (mimeMessage != null) {
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, attachmentBytes != null, "UTF-8");
                helper.setFrom(resolveEffectiveFromAddress());
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(textBody, htmlBody);
                if (attachmentBytes != null && attachmentFilename != null) {
                    helper.addAttachment(attachmentFilename, new ByteArrayResource(attachmentBytes));
                }
                mailSender.send(mimeMessage);
                log.info("HTML Ticket email sent successfully for {} to {}", logKey, recipient);
                return true;
            }
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(resolveEffectiveFromAddress());
            message.setTo(recipient);
            message.setSubject(subject);
            message.setText(textBody);
            mailSender.send(message);
            log.info("Email sent successfully for {} to {}", logKey, recipient);
            return true;
        } catch (Exception ex) {
            log.error("Failed to send email for {} to {}: {}", logKey, recipient, ex.getMessage());
            return false;
        }
    }

    private boolean sendViaResendApi(
            String recipient,
            String subject,
            String textBody,
            String htmlBody,
            String attachmentFilename,
            byte[] attachmentBytes,
            String logKey
    ) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", !customFromHeader.isEmpty() ? customFromHeader : "QueueFlow <onboarding@resend.dev>");
            payload.put("to", List.of(recipient));
            payload.put("subject", subject);
            payload.put("text", textBody);
            if (htmlBody != null) {
                payload.put("html", htmlBody);
            }
            if (attachmentBytes != null && attachmentFilename != null) {
                payload.put("attachments", List.of(Map.of(
                        "filename", attachmentFilename,
                        "content", Base64.getEncoder().encodeToString(attachmentBytes)
                )));
            }
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(resendApiUrl))
                    .header("Authorization", "Bearer " + resendApiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                log.info("Resend API email delivered for {} to {}", logKey, recipient);
                return true;
            }
            log.error("Resend API returned HTTP {} for {}: {}", resp.statusCode(), logKey, resp.body());
            return false;
        } catch (Exception ex) {
            log.error("Failed to send email via Resend API for {}: {}", logKey, ex.getMessage());
            return false;
        }
    }

    private String resolveActiveDriver() {
        if (!resendApiKey.isEmpty()) return "RESEND_API";
        if (mailSender != null && !fromEmail.isEmpty() && !mailPassword.isEmpty()) return "SMTP";
        return "UNCONFIGURED";
    }

    private String resolveEffectiveFromAddress() {
        return !customFromHeader.isEmpty() ? customFromHeader : fromEmail;
    }

    private String maskSender(String addr) {
        if (addr == null || addr.isBlank()) return "Not set";
        int at = addr.indexOf('@');
        if (at <= 1) return addr;
        return addr.charAt(0) + "***" + addr.substring(at);
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private boolean isConfigured() {
        return !resendApiKey.isEmpty() || (mailSender != null && !fromEmail.isEmpty() && !mailPassword.isEmpty());
    }
}
