package com.team9.appointment.dto.loyalty;

import java.time.LocalDateTime;
import java.util.List;

public class LoyaltyOverviewDto {

    private int pointsBalance;
    private String referralCode;
    private int pointsOnCompleted;
    private int pointsOnFeedback;
    private int pointsOnReferral;
    private int redemptionCostPoints;
    private String redemptionRewardLabel;
    private boolean eligibleToRedeem;
    private List<LoyaltyTxDto> transactions;

    public static class LoyaltyTxDto {
        private Long id;
        private Long userId;
        private String userName;
        private String userEmail;
        private String actionType;
        private int points;
        private String referenceKey;
        private String description;
        private LocalDateTime createdAt;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getUserId() {
            return userId;
        }

        public void setUserId(Long userId) {
            this.userId = userId;
        }

        public String getUserName() {
            return userName;
        }

        public void setUserName(String userName) {
            this.userName = userName;
        }

        public String getUserEmail() {
            return userEmail;
        }

        public void setUserEmail(String userEmail) {
            this.userEmail = userEmail;
        }

        public String getActionType() {
            return actionType;
        }

        public void setActionType(String actionType) {
            this.actionType = actionType;
        }

        public int getPoints() {
            return points;
        }

        public void setPoints(int points) {
            this.points = points;
        }

        public String getReferenceKey() {
            return referenceKey;
        }

        public void setReferenceKey(String referenceKey) {
            this.referenceKey = referenceKey;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }
    }

    public int getPointsBalance() {
        return pointsBalance;
    }

    public void setPointsBalance(int pointsBalance) {
        this.pointsBalance = pointsBalance;
    }

    public String getReferralCode() {
        return referralCode;
    }

    public void setReferralCode(String referralCode) {
        this.referralCode = referralCode;
    }

    public int getPointsOnCompleted() {
        return pointsOnCompleted;
    }

    public void setPointsOnCompleted(int pointsOnCompleted) {
        this.pointsOnCompleted = pointsOnCompleted;
    }

    public int getPointsOnFeedback() {
        return pointsOnFeedback;
    }

    public void setPointsOnFeedback(int pointsOnFeedback) {
        this.pointsOnFeedback = pointsOnFeedback;
    }

    public int getPointsOnReferral() {
        return pointsOnReferral;
    }

    public void setPointsOnReferral(int pointsOnReferral) {
        this.pointsOnReferral = pointsOnReferral;
    }

    public int getRedemptionCostPoints() {
        return redemptionCostPoints;
    }

    public void setRedemptionCostPoints(int redemptionCostPoints) {
        this.redemptionCostPoints = redemptionCostPoints;
    }

    public String getRedemptionRewardLabel() {
        return redemptionRewardLabel;
    }

    public void setRedemptionRewardLabel(String redemptionRewardLabel) {
        this.redemptionRewardLabel = redemptionRewardLabel;
    }

    public boolean isEligibleToRedeem() {
        return eligibleToRedeem;
    }

    public void setEligibleToRedeem(boolean eligibleToRedeem) {
        this.eligibleToRedeem = eligibleToRedeem;
    }

    public List<LoyaltyTxDto> getTransactions() {
        return transactions;
    }

    public void setTransactions(List<LoyaltyTxDto> transactions) {
        this.transactions = transactions;
    }
}
