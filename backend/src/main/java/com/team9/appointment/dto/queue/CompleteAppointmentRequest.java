package com.team9.appointment.dto.queue;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public class CompleteAppointmentRequest {

    @Size(max = 2000, message = "Completion notes cannot exceed 2000 characters")
    private String completionNotes;

    @Min(value = 1, message = "Follow-up days must be positive")
    @Max(value = 365, message = "Follow-up days cannot exceed 365")
    private Integer followUpSuggestedDays;

    public String getCompletionNotes() {
        return completionNotes;
    }

    public void setCompletionNotes(String completionNotes) {
        this.completionNotes = completionNotes;
    }

    public Integer getFollowUpSuggestedDays() {
        return followUpSuggestedDays;
    }

    public void setFollowUpSuggestedDays(Integer followUpSuggestedDays) {
        this.followUpSuggestedDays = followUpSuggestedDays;
    }
}
