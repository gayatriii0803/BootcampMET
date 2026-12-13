package com.team9.appointment.service;

import com.team9.appointment.dto.loyalty.LoyaltyOverviewDto;
import com.team9.appointment.dto.loyalty.UpdateLoyaltyRulesRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.LoyaltyRule;
import com.team9.appointment.entity.LoyaltyTransaction;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.LoyaltyRuleRepository;
import com.team9.appointment.repository.LoyaltyTransactionRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoyaltyService {

    private final LoyaltyRuleRepository ruleRepository;
    private final LoyaltyTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public LoyaltyService(
            LoyaltyRuleRepository ruleRepository,
            LoyaltyTransactionRepository transactionRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService
    ) {
        this.ruleRepository = ruleRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public LoyaltyRule getOrCreateRules() {
        return ruleRepository.findById(LoyaltyRule.DEFAULT_ID).orElseGet(() -> {
            LoyaltyRule r = new LoyaltyRule();
            r.setId(LoyaltyRule.DEFAULT_ID);
            r.setPointsOnCompleted(20);
            r.setPointsOnFeedback(5);
            r.setPointsOnReferral(25);
            r.setRedemptionCostPoints(50);
            r.setRedemptionRewardLabel("Priority Pass & INR 100 Consultation Credit");
            return ruleRepository.save(r);
        });
    }

    @Transactional
    public void awardForCompletedAppointment(Appointment appt) {
        if (appt == null || appt.getCustomer() == null || appt.getStatus() != AppointmentStatus.COMPLETED) {
            return;
        }
        LoyaltyRule rule = getOrCreateRules();
        int pts = rule.getPointsOnCompleted() != null ? rule.getPointsOnCompleted() : 20;
        awardUnique(
                appt.getCustomer(),
                "EARN_COMPLETED",
                pts,
                "APPT_COMPLETED_" + appt.getId(),
                "Earned " + pts + " pts for completing appointment " + appt.getBookingReference()
        );
    }

    @Transactional
    public void awardForFeedback(User customer, Long reviewId, String bookingRef) {
        if (customer == null || reviewId == null) return;
        LoyaltyRule rule = getOrCreateRules();
        int pts = rule.getPointsOnFeedback() != null ? rule.getPointsOnFeedback() : 5;
        awardUnique(
                customer,
                "EARN_FEEDBACK",
                pts,
                "FEEDBACK_" + reviewId,
                "Earned " + pts + " pts for submitting review on " + bookingRef
        );
    }

    @Transactional
    public void awardForReferral(User referrer, User referredUser) {
        if (referrer == null || referredUser == null || referrer.getId().equals(referredUser.getId())) {
            return;
        }
        LoyaltyRule rule = getOrCreateRules();
        int pts = rule.getPointsOnReferral() != null ? rule.getPointsOnReferral() : 25;
        awardUnique(
                referrer,
                "EARN_REFERRAL",
                pts,
                "REFERRAL_" + referredUser.getId(),
                "Earned " + pts + " pts for referring " + referredUser.getFullName()
        );
    }

    @Transactional
    public LoyaltyOverviewDto redeemReward(Long customerId) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        LoyaltyRule rule = getOrCreateRules();
        int cost = rule.getRedemptionCostPoints() != null ? rule.getRedemptionCostPoints() : 50;
        int balance = customer.getLoyaltyPointsBalance();
        if (balance < cost) {
            throw new ConflictException("You need " + cost + " points to redeem (" + balance + " available)");
        }

        customer.setLoyaltyPointsBalance(balance - cost);
        userRepository.save(customer);

        LoyaltyTransaction tx = new LoyaltyTransaction();
        tx.setUser(customer);
        tx.setActionType("REDEEM");
        tx.setPoints(-cost);
        tx.setReferenceKey("REDEEM_" + customer.getId() + "_" + System.currentTimeMillis());
        tx.setDescription("Redeemed: " + rule.getRedemptionRewardLabel() + " (-" + cost + " pts)");
        transactionRepository.save(tx);

        if (notificationService != null) {
            notificationService.sendNotification(
                    customer,
                    "Reward Redeemed!",
                    "You redeemed " + cost + " loyalty points for " + rule.getRedemptionRewardLabel() + ".",
                    NotificationType.QUEUE_UPDATE,
                    tx.getId()
            );
        }
        if (auditLogService != null) {
            auditLogService.log(customer.getId(), customer.getEmail(), customer.getRole().name(),
                    "LOYALTY_REDEEMED", "LOYALTY", tx.getId(), tx.getReferenceKey(), tx.getDescription());
        }
        return getCustomerOverview(customerId);
    }

    @Transactional(readOnly = true)
    public LoyaltyOverviewDto getCustomerOverview(Long customerId) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (customer.getReferralCode() == null || customer.getReferralCode().isBlank()) {
            customer.setReferralCode(generateReferralCode(customer.getId()));
            userRepository.save(customer);
        }
        LoyaltyRule rule = getOrCreateRules();
        int cost = rule.getRedemptionCostPoints() != null ? rule.getRedemptionCostPoints() : 50;
        int balance = customer.getLoyaltyPointsBalance();

        LoyaltyOverviewDto dto = new LoyaltyOverviewDto();
        dto.setPointsBalance(balance);
        dto.setReferralCode(customer.getReferralCode());
        dto.setPointsOnCompleted(rule.getPointsOnCompleted());
        dto.setPointsOnFeedback(rule.getPointsOnFeedback());
        dto.setPointsOnReferral(rule.getPointsOnReferral());
        dto.setRedemptionCostPoints(cost);
        dto.setRedemptionRewardLabel(rule.getRedemptionRewardLabel());
        dto.setEligibleToRedeem(balance >= cost);
        dto.setTransactions(
                transactionRepository.findByUserIdOrderByCreatedAtDesc(customerId)
                        .stream()
                        .map(this::toTxDto)
                        .toList()
        );
        return dto;
    }

    @Transactional(readOnly = true)
    public LoyaltyOverviewDto getAdminLoyaltyOverview() {
        LoyaltyRule rule = getOrCreateRules();
        LoyaltyOverviewDto dto = new LoyaltyOverviewDto();
        dto.setPointsOnCompleted(rule.getPointsOnCompleted());
        dto.setPointsOnFeedback(rule.getPointsOnFeedback());
        dto.setPointsOnReferral(rule.getPointsOnReferral());
        dto.setRedemptionCostPoints(rule.getRedemptionCostPoints());
        dto.setRedemptionRewardLabel(rule.getRedemptionRewardLabel());
        dto.setTransactions(
                transactionRepository.findAllWithUserOrderByCreatedAtDesc()
                        .stream()
                        .map(this::toTxDto)
                        .toList()
        );
        return dto;
    }

    @Transactional
    public LoyaltyOverviewDto updateRules(UpdateLoyaltyRulesRequest req, CustomUserDetails actor) {
        LoyaltyRule rule = getOrCreateRules();
        rule.setPointsOnCompleted(req.getPointsOnCompleted());
        rule.setPointsOnFeedback(req.getPointsOnFeedback());
        rule.setPointsOnReferral(req.getPointsOnReferral());
        rule.setRedemptionCostPoints(req.getRedemptionCostPoints());
        rule.setRedemptionRewardLabel(req.getRedemptionRewardLabel().trim());
        rule.setUpdatedAt(LocalDateTime.now());
        ruleRepository.save(rule);

        if (auditLogService != null) {
            auditLogService.log(actor, "LOYALTY_RULES_UPDATED", "LOYALTY", rule.getId(), "LOY-RULES",
                    "completed=" + rule.getPointsOnCompleted() + ", feedback=" + rule.getPointsOnFeedback()
                            + ", referral=" + rule.getPointsOnReferral() + ", cost=" + rule.getRedemptionCostPoints());
        }
        return getAdminLoyaltyOverview();
    }

    @Transactional
    public void adminAdjustPoints(Long userId, int pointsDelta, String reason, CustomUserDetails actor) {
        if (pointsDelta == 0) {
            throw new BadRequestException("Points adjustment cannot be zero");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        int next = Math.max(0, user.getLoyaltyPointsBalance() + pointsDelta);
        user.setLoyaltyPointsBalance(next);
        userRepository.save(user);

        LoyaltyTransaction tx = new LoyaltyTransaction();
        tx.setUser(user);
        tx.setActionType("ADMIN_ADJUST");
        tx.setPoints(pointsDelta);
        tx.setReferenceKey("ADMIN_" + user.getId() + "_" + System.currentTimeMillis());
        tx.setDescription(reason != null && !reason.isBlank() ? reason.trim() : "Admin loyalty points adjustment");
        transactionRepository.save(tx);

        if (auditLogService != null) {
            auditLogService.log(actor, "LOYALTY_ADMIN_ADJUSTED", "LOYALTY", tx.getId(), "USR-" + user.getId(),
                    "Adjusted " + pointsDelta + " pts for " + user.getEmail() + " (balance=" + next + ")");
        }
    }

    public static String generateReferralCode(Long userId) {
        return "T9REF" + (userId != null ? userId : System.currentTimeMillis() % 10000);
    }

    private void awardUnique(User user, String actionType, int points, String referenceKey, String description) {
        if (points <= 0 || transactionRepository.existsByReferenceKey(referenceKey)) {
            return;
        }
        user.setLoyaltyPointsBalance(user.getLoyaltyPointsBalance() + points);
        userRepository.save(user);

        LoyaltyTransaction tx = new LoyaltyTransaction();
        tx.setUser(user);
        tx.setActionType(actionType);
        tx.setPoints(points);
        tx.setReferenceKey(referenceKey);
        tx.setDescription(description);
        transactionRepository.save(tx);
    }

    private LoyaltyOverviewDto.LoyaltyTxDto toTxDto(LoyaltyTransaction t) {
        LoyaltyOverviewDto.LoyaltyTxDto dto = new LoyaltyOverviewDto.LoyaltyTxDto();
        dto.setId(t.getId());
        if (t.getUser() != null) {
            dto.setUserId(t.getUser().getId());
            dto.setUserName(t.getUser().getFullName());
            dto.setUserEmail(t.getUser().getEmail());
        }
        dto.setActionType(t.getActionType());
        dto.setPoints(t.getPoints());
        dto.setReferenceKey(t.getReferenceKey());
        dto.setDescription(t.getDescription());
        dto.setCreatedAt(t.getCreatedAt());
        return dto;
    }
}
