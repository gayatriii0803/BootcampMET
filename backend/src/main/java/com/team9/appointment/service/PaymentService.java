package com.team9.appointment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.payment.PaymentOrderResponseDto;
import com.team9.appointment.dto.payment.PaymentTransactionDto;
import com.team9.appointment.dto.payment.PaymentVerifyRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.PaymentTransaction;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.PaymentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.PaymentTransactionRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final String razorpayKeyId;
    private final String razorpayKeySecret;
    private final PaymentTransactionRepository paymentRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public PaymentService(
            @Value("${app.razorpay.key-id:}") String razorpayKeyId,
            @Value("${app.razorpay.key-secret:}") String razorpayKeySecret,
            PaymentTransactionRepository paymentRepository,
            AppointmentRepository appointmentRepository,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher
    ) {
        this(
                razorpayKeyId,
                razorpayKeySecret,
                paymentRepository,
                appointmentRepository,
                auditLogService,
                eventPublisher,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
                new ObjectMapper()
        );
    }

    public PaymentService(
            String razorpayKeyId,
            String razorpayKeySecret,
            PaymentTransactionRepository paymentRepository,
            AppointmentRepository appointmentRepository,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher,
            HttpClient httpClient,
            ObjectMapper objectMapper
    ) {
        this.razorpayKeyId = razorpayKeyId != null ? razorpayKeyId.trim() : "";
        this.razorpayKeySecret = razorpayKeySecret != null ? razorpayKeySecret.trim() : "";
        this.paymentRepository = paymentRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return !razorpayKeyId.isEmpty() && !razorpayKeySecret.isEmpty();
    }

    @Transactional
    public PaymentOrderResponseDto createOrder(Long appointmentId, Long customerId) {
        if (appointmentId == null) {
            throw new BadRequestException("Appointment ID is required");
        }
        Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        if (!appt.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You can only pay for your own appointments");
        }
        if (appt.getStatus() == AppointmentStatus.CANCELLED || appt.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new ConflictException("Cannot initiate payment for a " + appt.getStatus() + " appointment");
        }
        if (paymentRepository.existsByAppointmentIdAndStatus(appointmentId, PaymentStatus.SUCCESS)
                || appt.getPaymentStatus() == PaymentStatus.SUCCESS) {
            throw new ConflictException("Appointment " + appt.getBookingReference() + " is already paid");
        }

        BigDecimal fee = appt.getQuotedFee() != null
                ? appt.getQuotedFee()
                : (appt.getProvider().getConsultationFee() != null
                        ? appt.getProvider().getConsultationFee()
                        : new BigDecimal("500.00"));
        long amountPaise = fee.multiply(BigDecimal.valueOf(100)).longValue();
        String receiptNo = "RCP-" + appt.getBookingReference() + "-" + (System.currentTimeMillis() % 10000);

        PaymentOrderResponseDto dto = new PaymentOrderResponseDto();
        dto.setAppointmentId(appt.getId());
        dto.setBookingReference(appt.getBookingReference());
        dto.setReceiptNumber(receiptNo);
        dto.setAmount(fee);
        dto.setAmountInPaise(amountPaise);
        dto.setCurrency("INR");

        if (!isConfigured()) {
            dto.setRazorpayConfigured(false);
            dto.setNotice(
                    "Razorpay test credentials (RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET) are not configured. "
                            + "Set those environment variables to create real Razorpay test-mode orders and open checkout."
            );
            return dto;
        }

        try {
            String auth = Base64.getEncoder()
                    .encodeToString((razorpayKeyId + ":" + razorpayKeySecret).getBytes(StandardCharsets.UTF_8));
            String bodyJson = objectMapper.writeValueAsString(Map.of(
                    "amount", amountPaise,
                    "currency", "INR",
                    "receipt", receiptNo,
                    "notes", Map.of(
                            "bookingReference", appt.getBookingReference(),
                            "appointmentId", String.valueOf(appt.getId())
                    )
            ));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.razorpay.com/v1/orders"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(bodyJson))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BadRequestException("Razorpay order creation failed (" + response.statusCode() + "): " + response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            String rzpOrderId = root.path("id").asText();

            PaymentTransaction tx = new PaymentTransaction();
            tx.setAppointment(appt);
            tx.setCustomer(appt.getCustomer());
            tx.setProvider(appt.getProvider());
            tx.setReceiptNumber(receiptNo);
            tx.setRazorpayOrderId(rzpOrderId);
            tx.setAmount(fee);
            tx.setCurrency("INR");
            tx.setStatus(PaymentStatus.PENDING);
            PaymentTransaction saved = paymentRepository.save(tx);

            appt.setPaymentStatus(PaymentStatus.PENDING);
            appointmentRepository.save(appt);

            if (auditLogService != null) {
                auditLogService.log(appt.getCustomer().getId(), appt.getCustomer().getEmail(), "CUSTOMER",
                        "PAYMENT_ORDER_CREATED", "PAYMENT", saved.getId(), receiptNo,
                        "Created Razorpay order " + rzpOrderId + " for INR " + fee);
            }

            dto.setTransactionId(saved.getId());
            dto.setRazorpayOrderId(rzpOrderId);
            dto.setKeyId(razorpayKeyId);
            dto.setRazorpayConfigured(true);
            dto.setNotice("Razorpay test order created. Complete payment and verify signature server-side.");
            return dto;
        } catch (BadRequestException | ConflictException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Unable to reach Razorpay API: " + ex.getMessage());
        }
    }

    @Transactional
    public PaymentTransactionDto verifyPayment(PaymentVerifyRequest request, Long customerId) {
        if (!isConfigured()) {
            throw new BadRequestException("Razorpay credentials are not configured; cannot verify payment signature.");
        }

        PaymentTransaction tx = paymentRepository.findByRazorpayOrderId(request.getRazorpayOrderId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found"));

        if (!tx.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You cannot verify another user's payment");
        }
        if (!tx.getAppointment().getId().equals(request.getAppointmentId())) {
            throw new BadRequestException("Payment order does not match appointment ID");
        }
        if (tx.getStatus() == PaymentStatus.SUCCESS) {
            return toDto(tx);
        }

        String payload = request.getRazorpayOrderId().trim() + "|" + request.getRazorpayPaymentId().trim();
        String expectedSignature = hmacSha256Hex(payload, razorpayKeySecret);
        boolean valid = MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                request.getRazorpaySignature().trim().getBytes(StandardCharsets.UTF_8)
        );

        if (!valid) {
            tx.setStatus(PaymentStatus.FAILED);
            tx.setFailureReason("Invalid Razorpay HMAC-SHA256 payment signature");
            paymentRepository.save(tx);
            if (auditLogService != null) {
                auditLogService.log(tx.getCustomer().getId(), tx.getCustomer().getEmail(), "CUSTOMER",
                        "PAYMENT_VERIFICATION_FAILED", "PAYMENT", tx.getId(), tx.getReceiptNumber(),
                        "Signature verification failed for order " + tx.getRazorpayOrderId());
            }
            throw new BadRequestException("Payment signature verification failed; appointment was NOT marked paid.");
        }

        tx.setRazorpayPaymentId(request.getRazorpayPaymentId().trim());
        tx.setRazorpaySignature(request.getRazorpaySignature().trim());
        tx.setStatus(PaymentStatus.SUCCESS);
        tx.setFailureReason(null);
        PaymentTransaction saved = paymentRepository.save(tx);

        Appointment appt = saved.getAppointment();
        appt.setPaymentStatus(PaymentStatus.SUCCESS);
        appt.setPaidAmount(saved.getAmount());
        appointmentRepository.save(appt);

        if (auditLogService != null) {
            auditLogService.log(tx.getCustomer().getId(), tx.getCustomer().getEmail(), "CUSTOMER",
                    "PAYMENT_VERIFIED", "PAYMENT", saved.getId(), saved.getReceiptNumber(),
                    "Verified Razorpay payment " + saved.getRazorpayPaymentId() + " for INR " + saved.getAmount());
        }

        if (eventPublisher != null) {
            eventPublisher.publishEvent(new AppointmentSmsEvent(
                    AppointmentSmsEvent.EventType.PAYMENT_CONFIRMED,
                    appt.getId(),
                    appt.getBookingReference(),
                    appt.getCustomer().getFullName(),
                    appt.getCustomer().getPhone(),
                    appt.getProvider().getUser().getFullName(),
                    appt.getTimeSlot().getSlotDate(),
                    appt.getTimeSlot().getStartTime(),
                    appt.getCustomer().getEmail(),
                    appt.getTokenNumber()
            ));
        }
        return toDto(saved);
    }

    @Transactional
    public PaymentTransactionDto recordFailure(String razorpayOrderId, String reason, Long customerId) {
        if (razorpayOrderId == null || razorpayOrderId.isBlank()) {
            throw new BadRequestException("Razorpay order ID is required");
        }
        PaymentTransaction tx = paymentRepository.findByRazorpayOrderId(razorpayOrderId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found"));
        if (!tx.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("Unauthorized payment update");
        }
        if (tx.getStatus() == PaymentStatus.SUCCESS) {
            return toDto(tx);
        }
        tx.setStatus(PaymentStatus.FAILED);
        tx.setFailureReason(reason != null && !reason.isBlank() ? reason.trim() : "Payment cancelled or failed at gateway");
        PaymentTransaction saved = paymentRepository.save(tx);
        saved.getAppointment().setPaymentStatus(PaymentStatus.FAILED);
        appointmentRepository.save(saved.getAppointment());

        if (auditLogService != null) {
            auditLogService.log(customerId, tx.getCustomer().getEmail(), "CUSTOMER",
                    "PAYMENT_FAILED", "PAYMENT", saved.getId(), saved.getReceiptNumber(), saved.getFailureReason());
        }
        return toDto(saved);
    }

    @Transactional
    public PaymentTransactionDto refundTransaction(Long transactionId, String reason, CustomUserDetails actor) {
        if (actor == null || actor.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can process refunds");
        }
        PaymentTransaction tx = paymentRepository.findByIdWithDetails(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
        if (tx.getStatus() != PaymentStatus.SUCCESS) {
            throw new ConflictException("Only SUCCESS transactions can be refunded (current: " + tx.getStatus() + ")");
        }
        tx.setStatus(PaymentStatus.REFUNDED);
        tx.setRefundReference("RFND-" + System.currentTimeMillis());
        tx.setRefundedAt(LocalDateTime.now());
        if (reason != null && !reason.isBlank()) {
            tx.setFailureReason("Refund reason: " + reason.trim());
        }
        PaymentTransaction saved = paymentRepository.save(tx);

        Appointment appt = saved.getAppointment();
        appt.setPaymentStatus(PaymentStatus.REFUNDED);
        appointmentRepository.save(appt);

        if (auditLogService != null) {
            auditLogService.log(actor, "PAYMENT_REFUNDED", "PAYMENT", saved.getId(), saved.getReceiptNumber(),
                    "Marked transaction refunded (" + saved.getRefundReference() + ")");
        }
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentTransactionDto> getMyTransactions(Long customerId) {
        return paymentRepository.findByCustomerIdWithDetails(customerId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentTransactionDto> getAllTransactions() {
        return paymentRepository.findAllWithDetails()
                .stream()
                .map(this::toDto)
                .toList();
    }

    public static String hmacSha256Hex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(raw.length * 2);
            for (byte b : raw) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC calculation failed", ex);
        }
    }

    private PaymentTransactionDto toDto(PaymentTransaction t) {
        PaymentTransactionDto dto = new PaymentTransactionDto();
        dto.setId(t.getId());
        dto.setAppointmentId(t.getAppointment().getId());
        dto.setBookingReference(t.getAppointment().getBookingReference());
        dto.setCustomerId(t.getCustomer().getId());
        dto.setCustomerName(t.getCustomer().getFullName());
        dto.setCustomerEmail(t.getCustomer().getEmail());
        dto.setProviderId(t.getProvider().getId());
        dto.setProviderName(t.getProvider().getUser().getFullName());
        Branch branch = t.getAppointment().getBranch() != null
                ? t.getAppointment().getBranch()
                : t.getProvider().getBranch();
        dto.setBranchName(branch != null ? branch.getName() + " (" + branch.getCity() + ")" : t.getProvider().getClinicOrLocation());
        dto.setReceiptNumber(t.getReceiptNumber());
        dto.setRazorpayOrderId(t.getRazorpayOrderId());
        dto.setRazorpayPaymentId(t.getRazorpayPaymentId());
        dto.setAmount(t.getAmount());
        dto.setCurrency(t.getCurrency());
        dto.setStatus(t.getStatus());
        dto.setFailureReason(t.getFailureReason());
        dto.setRefundReference(t.getRefundReference());
        dto.setRefundedAt(t.getRefundedAt());
        dto.setSlotDate(t.getAppointment().getTimeSlot().getSlotDate());
        dto.setStartTime(t.getAppointment().getTimeSlot().getStartTime());
        dto.setCreatedAt(t.getCreatedAt());
        return dto;
    }
}
