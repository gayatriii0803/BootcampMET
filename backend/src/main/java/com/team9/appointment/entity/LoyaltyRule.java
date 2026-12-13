package com.team9.appointment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "loyalty_rules")
public class LoyaltyRule {

    public static final Long DEFAULT_ID = 1L;

    @Id
    private Long id = DEFAULT_ID;

    @Column(name = "points_on_completed", nullable = false)
    private Integer pointsOnCompleted = 20;

    @Column(name = "points_on_feedback", nullable = false)
    private Integer pointsOnFeedback = 5;

    @Column(name = "points_on_referral", nullable = false)
    private Integer pointsOnReferral = 25;

    @Column(name = "redemption_cost_points", nullable = false)
    private Integer redemptionCostPoints = 50;

    @Column(name = "redemption_reward_label", nullable = false, length = 120)
    private String redemptionRewardLabel = "Priority Pass & INR 100 Consultation Credit";

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
