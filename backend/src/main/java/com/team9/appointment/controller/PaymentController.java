package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.payment.PaymentOrderResponseDto;
import com.team9.appointment.dto.payment.PaymentTransactionDto;
import com.team9.appointment.dto.payment.PaymentVerifyRequest;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.PaymentService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/orders")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<PaymentOrderResponseDto>> createOrder(
            @RequestBody Map<String, Long> body,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        Long appointmentId = body.get("appointmentId");
        return ResponseEntity.ok(
                ApiResponse.ok("Payment order processed", paymentService.createOrder(appointmentId, currentUser.getId()))
        );
    }

    @PostMapping("/verify")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<PaymentTransactionDto>> verifyPayment(
            @Valid @RequestBody PaymentVerifyRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Payment verified and appointment marked PAID",
                        paymentService.verifyPayment(request, currentUser.getId()))
        );
    }

    @PostMapping("/fail")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<PaymentTransactionDto>> recordFailure(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Payment failure recorded",
                        paymentService.recordFailure(body.get("razorpayOrderId"), body.get("reason"), currentUser.getId()))
        );
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<List<PaymentTransactionDto>>> getMyTransactions(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Payment history fetched", paymentService.getMyTransactions(currentUser.getId()))
        );
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<PaymentTransactionDto>>> getAllTransactions() {
        return ResponseEntity.ok(
                ApiResponse.ok("All payment transactions fetched", paymentService.getAllTransactions())
        );
    }

    @PostMapping("/{transactionId}/refund")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PaymentTransactionDto>> refundTransaction(
            @PathVariable Long transactionId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails currentAdmin
    ) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(
                ApiResponse.ok("Refund recorded", paymentService.refundTransaction(transactionId, reason, currentAdmin))
        );
    }
}
