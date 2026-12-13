package com.team9.appointment.dto.chatbot;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.dto.queue.CustomerQueueTrackingDto;
import com.team9.appointment.dto.slot.SlotRecommendationDto;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public class ChatbotResponseDto {

    private String reply;
    private String detectedIntent;
    private ParsedEntities parsedEntities;
    private List<ProviderResponseDto> providers;
    private List<SlotRecommendationDto> slots;
    private List<AppointmentResponseDto> appointments;
    private List<CustomerQueueTrackingDto> queueStatuses;
    private PendingActionDto pendingAction;
    private boolean requiresConfirmation;
    private String spokenReply;
    private boolean aiEnhanced;

    public static class ParsedEntities {
        private String providerName;
        private Long providerId;
        private String department;
        private LocalDate date;
        private LocalTime time;
        private LocalTime afterTime;
        private LocalTime beforeTime;
        private boolean preferLowWait;
        private String bookingReference;

        public String getProviderName() {
            return providerName;
        }

        public void setProviderName(String providerName) {
            this.providerName = providerName;
        }

        public Long getProviderId() {
            return providerId;
        }

        public void setProviderId(Long providerId) {
            this.providerId = providerId;
        }

        public String getDepartment() {
            return department;
        }

        public void setDepartment(String department) {
            this.department = department;
        }

        public LocalDate getDate() {
            return date;
        }

        public void setDate(LocalDate date) {
            this.date = date;
        }

        public LocalTime getTime() {
            return time;
        }

        public void setTime(LocalTime time) {
            this.time = time;
        }

        public String getBookingReference() {
            return bookingReference;
        }

        public void setBookingReference(String bookingReference) {
            this.bookingReference = bookingReference;
        }

        public LocalTime getAfterTime() {
            return afterTime;
        }

        public void setAfterTime(LocalTime afterTime) {
            this.afterTime = afterTime;
        }

        public LocalTime getBeforeTime() {
            return beforeTime;
        }

        public void setBeforeTime(LocalTime beforeTime) {
            this.beforeTime = beforeTime;
        }

        public boolean isPreferLowWait() {
            return preferLowWait;
        }

        public void setPreferLowWait(boolean preferLowWait) {
            this.preferLowWait = preferLowWait;
        }
    }

    public static class PendingActionDto {
        private String actionType; // BOOK | CANCEL | RESCHEDULE
        private String summary;
        private Long slotId;
        private Long appointmentId;
        private Long newTimeSlotId;
        private String confirmationPrompt;

        public String getActionType() {
            return actionType;
        }

        public void setActionType(String actionType) {
            this.actionType = actionType;
        }

        public String getSummary() {
            return summary;
        }

        public void setSummary(String summary) {
            this.summary = summary;
        }

        public Long getSlotId() {
            return slotId;
        }

        public void setSlotId(Long slotId) {
            this.slotId = slotId;
        }

        public Long getAppointmentId() {
            return appointmentId;
        }

        public void setAppointmentId(Long appointmentId) {
            this.appointmentId = appointmentId;
        }

        public Long getNewTimeSlotId() {
            return newTimeSlotId;
        }

        public void setNewTimeSlotId(Long newTimeSlotId) {
            this.newTimeSlotId = newTimeSlotId;
        }

        public String getConfirmationPrompt() {
            return confirmationPrompt;
        }

        public void setConfirmationPrompt(String confirmationPrompt) {
            this.confirmationPrompt = confirmationPrompt;
        }
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public String getDetectedIntent() {
        return detectedIntent;
    }

    public void setDetectedIntent(String detectedIntent) {
        this.detectedIntent = detectedIntent;
    }

    public ParsedEntities getParsedEntities() {
        return parsedEntities;
    }

    public void setParsedEntities(ParsedEntities parsedEntities) {
        this.parsedEntities = parsedEntities;
    }

    public List<ProviderResponseDto> getProviders() {
        return providers;
    }

    public void setProviders(List<ProviderResponseDto> providers) {
        this.providers = providers;
    }

    public List<SlotRecommendationDto> getSlots() {
        return slots;
    }

    public void setSlots(List<SlotRecommendationDto> slots) {
        this.slots = slots;
    }

    public List<AppointmentResponseDto> getAppointments() {
        return appointments;
    }

    public void setAppointments(List<AppointmentResponseDto> appointments) {
        this.appointments = appointments;
    }

    public List<CustomerQueueTrackingDto> getQueueStatuses() {
        return queueStatuses;
    }

    public void setQueueStatuses(List<CustomerQueueTrackingDto> queueStatuses) {
        this.queueStatuses = queueStatuses;
    }

    public PendingActionDto getPendingAction() {
        return pendingAction;
    }

    public void setPendingAction(PendingActionDto pendingAction) {
        this.pendingAction = pendingAction;
    }

    public boolean isRequiresConfirmation() {
        return requiresConfirmation;
    }

    public void setRequiresConfirmation(boolean requiresConfirmation) {
        this.requiresConfirmation = requiresConfirmation;
    }

    public String getSpokenReply() {
        return spokenReply;
    }

    public void setSpokenReply(String spokenReply) {
        this.spokenReply = spokenReply;
    }

    public boolean isAiEnhanced() {
        return aiEnhanced;
    }

    public void setAiEnhanced(boolean aiEnhanced) {
        this.aiEnhanced = aiEnhanced;
    }
}
