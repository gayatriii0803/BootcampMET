package com.team9.appointment.dto.chatbot;

import jakarta.validation.constraints.NotBlank;

public class ChatbotMessageRequest {

    @NotBlank(message = "Message or voice transcript cannot be empty")
    private String message;

    private String inputMode = "TEXT";

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getInputMode() {
        return inputMode;
    }

    public void setInputMode(String inputMode) {
        this.inputMode = inputMode;
    }
}
