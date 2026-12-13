package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.chatbot.ChatbotConfirmRequest;
import com.team9.appointment.dto.chatbot.ChatbotMessageRequest;
import com.team9.appointment.dto.chatbot.ChatbotResponseDto;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.ChatbotService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

    private final ChatbotService chatbotService;

    public ChatbotController(ChatbotService chatbotService) {
        this.chatbotService = chatbotService;
    }

    @PostMapping("/message")
    public ResponseEntity<ApiResponse<ChatbotResponseDto>> chat(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody ChatbotMessageRequest request
    ) {
        ChatbotResponseDto response = chatbotService.processMessage(
                request.getMessage(),
                request.getInputMode(),
                currentUser
        );
        return ResponseEntity.ok(ApiResponse.ok("Assistant response ready", response));
    }

    @PostMapping("/voice")
    public ResponseEntity<ApiResponse<ChatbotResponseDto>> parseVoiceCommand(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody ChatbotMessageRequest request
    ) {
        ChatbotResponseDto response = chatbotService.processMessage(
                request.getMessage(),
                "VOICE",
                currentUser
        );
        return ResponseEntity.ok(ApiResponse.ok("Voice command processed", response));
    }

    @PostMapping("/confirm")
    public ResponseEntity<ApiResponse<AppointmentResponseDto>> confirmAction(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody ChatbotConfirmRequest request
    ) {
        AppointmentResponseDto result = chatbotService.executeConfirmedAction(request, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Assistant action confirmed and executed", result));
    }
}
