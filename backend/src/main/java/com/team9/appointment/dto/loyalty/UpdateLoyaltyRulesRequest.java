package com.team9.appointment.dto.loyalty;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class UpdateLoyaltyRulesRequest {

    @NotNull @Min(0) @Max(500)
    private Integer pointsOnCompleted;

    @NotNull @Min(0) @Max(500)
    private Integer pointsOnFeedback;

    @NotNull @Min(0) @Max(500)
    private Integer pointsOnReferral;

    @NotNull @Min(5) @Max(5000)
    private Integer redemptionCostPoints;

    @NotBlank
    private String redemptionRewardLabel;

    public Integer getPointsOnCompleted() {
        return pointsOnCompleted;
    }

    public void setPointsOnCompleted(Integer pointsOnCompleted) {
        this.pointsOnCompleted = pointsOnCompleted;
    }

    public Integer getPointsOnFeedback() {
        return pointsOnFeedback;
    }

    public void setPointsOnFeedback(Integer pointsOnFeedback) {
        this.pointsOnFeedback = pointsOnFeedback;
    }

    public Integer getPointsOnReferral() {
        return pointsOnReferral;
    }

    public void setPointsOnReferral(Integer pointsOnReferral) {
        this.pointsOnReferral = pointsOnReferral;
    }

    public Integer getRedemptionCostPoints() {
        return redemptionCostPoints;
    }

    public void setRedemptionCostPoints(Integer redemptionCostPoints) {
        this.redemptionCostPoints = redemptionCostPoints;
    }

    public String getRedemptionRewardLabel() {
        return redemptionRewardLabel;
    }

    public void setRedemptionRewardLabel(String redemptionRewardLabel) {
        this.redemptionRewardLabel = redemptionRewardLabel;
    }
}
