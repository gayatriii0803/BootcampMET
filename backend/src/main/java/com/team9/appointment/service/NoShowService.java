package com.team9.appointment.service;

import com.team9.appointment.dto.admin.CustomerRiskDto;
import com.team9.appointment.dto.admin.NoShowAnalyticsDto;
import com.team9.appointment.dto.admin.NoShowPolicyRequest;
import com.team9.appointment.dto.admin.UserRestrictionRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.PlatformPolicy;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.PlatformPolicyRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoShowService {

    private static final List<AppointmentStatus> ACTIVE_BOOKING_STATUSES = List.of(
            AppointmentStatus.BOOKED,
            AppointmentStatus.CHECKED_IN,
            AppointmentStatus.WAITING,
            AppointmentStatus.SERVING,
            AppointmentStatus.IN_PROGRESS
    );

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final PlatformPolicyRepository policyRepository;
    private final AuditLogService auditLogService;

    public NoShowService(
            UserRepository userRepository,
            AppointmentRepository appointmentRepository,
            PlatformPolicyRepository policyRepository,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.policyRepository = policyRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PlatformPolicy getOrCreatePolicy() {
        return policyRepository.findById(PlatformPolicy.DEFAULT_ID).orElseGet(() -> {
            PlatformPolicy p = new PlatformPolicy();
            p.setId(PlatformPolicy.DEFAULT_ID);
            p.setNoShowRestrictionThreshold(3);
            p.setMaxActiveBookingsWhenRestricted(1);
            p.setEnforceActiveBookingCap(true);
            return policyRepository.save(p);
        });
    }

    /**
     * Checks explicit admin restrictions or repeated confirmed NO_SHOW threshold policy.
     * Never rejects solely from predicted risk score.
     */
    @Transactional(readOnly = true)
    public void validateBookingAllowed(User customer) {
        if (customer == null) return;
        PlatformPolicy policy = getOrCreatePolicy();
        List<Appointment> history = appointmentRepository.findByCustomerIdWithDetails(customer.getId(), null);

        long noShowCount = history.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.NO_SHOW)
                .count();
        long activeCount = history.stream()
                .filter(a -> ACTIVE_BOOKING_STATUSES.contains(a.getStatus()))
                .count();

        boolean manuallyRestricted = Boolean.TRUE.equals(customer.getBookingRestricted());
        boolean thresholdTriggered = Boolean.TRUE.equals(policy.getEnforceActiveBookingCap())
                && policy.getNoShowRestrictionThreshold() != null
                && noShowCount >= policy.getNoShowRestrictionThreshold();

        if (manuallyRestricted || thresholdTriggered) {
            int maxAllowed = policy.getMaxActiveBookingsWhenRestricted() != null
                    ? policy.getMaxActiveBookingsWhenRestricted()
                    : 1;
            if (maxAllowed <= 0) {
                throw new ConflictException(
                        "New bookings are temporarily restricted for this account"
                                + (customer.getRestrictionReason() != null
                                        ? " (" + customer.getRestrictionReason() + ")"
                                        : " due to repeated missed appointments")
                                + ". Please contact support."
                );
            }
            if (activeCount >= maxAllowed) {
                throw new ConflictException(
                        "Booking limit reached (" + maxAllowed + " active appointment allowed for restricted accounts"
                                + (thresholdTriggered ? " with " + noShowCount + " missed appointments" : "")
                                + "). Complete or cancel an existing booking first."
                );
            }
        }
    }

    @Transactional(readOnly = true)
    public CustomerRiskDto calculateCustomerRisk(User user, List<Appointment> customerAppointments) {
        List<Appointment> list = customerAppointments != null ? customerAppointments : List.of();
        int total = list.size();
        int completed = (int) list.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
        int noShows = (int) list.stream().filter(a -> a.getStatus() == AppointmentStatus.NO_SHOW).count();
        int cancelled = (int) list.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).count();
        int totalSkips = list.stream().mapToInt(a -> a.getSkippedCount() != null ? a.getSkippedCount() : 0).sum();

        int settled = completed + noShows + cancelled;
        double noShowRate = settled > 0 ? Math.round(((noShows * 100.0) / settled) * 10.0) / 10.0 : 0.0;

        int score = 0;
        List<String> factors = new ArrayList<>();

        if (noShows > 0) {
            int pts = Math.min(60, noShows * 25);
            score += pts;
            factors.add("+" + pts + " pts: " + noShows + " missed appointment(s) [NO_SHOW]");
        }
        if (noShowRate >= 25.0 && noShows > 0) {
            score += 20;
            factors.add("+20 pts: High historical no-show rate (" + noShowRate + "%)");
        } else if (noShowRate >= 10.0 && noShows > 0) {
            score += 10;
            factors.add("+10 pts: Elevated no-show rate (" + noShowRate + "%)");
        }
        if (cancelled > 0) {
            int cancelPts = Math.min(25, cancelled * 8);
            score += cancelPts;
            factors.add("+" + cancelPts + " pts: " + cancelled + " cancellation(s)");
        }
        if (totalSkips >= 2) {
            int skipPts = Math.min(15, totalSkips * 4);
            score += skipPts;
            factors.add("+" + skipPts + " pts: " + totalSkips + " queue skip(s)");
        }
        if (completed >= 3 && noShows == 0) {
            score -= 10;
            factors.add("-10 pts: Reliable attendance (" + completed + " completed visits)");
        }

        score = Math.max(0, Math.min(100, score));
        String riskLevel = score >= 60 ? "HIGH" : (score >= 30 ? "MEDIUM" : "LOW");
        if (factors.isEmpty()) {
            factors.add("0 pts: Clean attendance history");
        }

        CustomerRiskDto dto = new CustomerRiskDto();
        dto.setUserId(user.getId());
        dto.setFullName(user.getFullName());
        dto.setEmail(user.getEmail());
        dto.setTotalAppointments(total);
        dto.setCompletedCount(completed);
        dto.setNoShowCount(noShows);
        dto.setCancelledCount(cancelled);
        dto.setNoShowRatePercent(noShowRate);
        dto.setRiskScore(score);
        dto.setRiskLevel(riskLevel);
        dto.setRiskFactors(factors);
        dto.setBookingRestricted(Boolean.TRUE.equals(user.getBookingRestricted()));
        dto.setRestrictionReason(user.getRestrictionReason());
        return dto;
    }

    @Transactional(readOnly = true)
    public NoShowAnalyticsDto getNoShowAnalytics() {
        PlatformPolicy policy = getOrCreatePolicy();
        List<User> customers = userRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .filter(u -> u.getRole() == Role.CUSTOMER)
                .toList();
        List<Appointment> allAppts = appointmentRepository.findAllWithDetails();
        Map<Long, List<Appointment>> byCustomer = allAppts.stream()
                .collect(Collectors.groupingBy(a -> a.getCustomer().getId()));

        List<CustomerRiskDto> risks = customers.stream()
                .map(c -> calculateCustomerRisk(c, byCustomer.getOrDefault(c.getId(), List.of())))
                .sorted(Comparator.comparingInt(CustomerRiskDto::getRiskScore).reversed()
                        .thenComparingInt(CustomerRiskDto::getNoShowCount).reversed())
                .toList();

        long totalNoShows = allAppts.stream().filter(a -> a.getStatus() == AppointmentStatus.NO_SHOW).count();
        double rate = allAppts.isEmpty() ? 0.0
                : Math.round(((totalNoShows * 100.0) / allAppts.size()) * 10.0) / 10.0;

        NoShowAnalyticsDto dto = new NoShowAnalyticsDto();
        dto.setTotalAppointments(allAppts.size());
        dto.setTotalNoShows(totalNoShows);
        dto.setOverallNoShowRate(rate);
        dto.setHighRiskCustomerCount(risks.stream().filter(r -> "HIGH".equals(r.getRiskLevel())).count());
        dto.setMediumRiskCustomerCount(risks.stream().filter(r -> "MEDIUM".equals(r.getRiskLevel())).count());
        dto.setRestrictedCustomerCount(risks.stream().filter(CustomerRiskDto::isBookingRestricted).count());
        dto.setNoShowRestrictionThreshold(policy.getNoShowRestrictionThreshold());
        dto.setMaxActiveBookingsWhenRestricted(policy.getMaxActiveBookingsWhenRestricted());
        dto.setEnforceActiveBookingCap(Boolean.TRUE.equals(policy.getEnforceActiveBookingCap()));
        dto.setFullRefundHoursThreshold(policy.getFullRefundHoursThreshold());
        dto.setLateRefundPercent(policy.getLateRefundPercent());
        dto.setCustomerRisks(risks);
        return dto;
    }

    @Transactional
    public CustomerRiskDto updateUserRestriction(
            Long userId,
            UserRestrictionRequest request,
            CustomUserDetails actor
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        boolean restricted = Boolean.TRUE.equals(request.getRestricted());
        user.setBookingRestricted(restricted);
        user.setRestrictionReason(
                restricted && request.getReason() != null && !request.getReason().isBlank()
                        ? request.getReason().trim()
                        : (restricted ? "Restricted by Admin due to repeated no-shows" : null)
        );
        User saved = userRepository.save(user);

        if (auditLogService != null) {
            auditLogService.log(
                    actor,
                    "USER_RESTRICTION_UPDATED",
                    "USER",
                    saved.getId(),
                    "USR-" + saved.getId(),
                    "Set bookingRestricted=" + restricted + " for " + saved.getEmail()
                            + (saved.getRestrictionReason() != null ? " (" + saved.getRestrictionReason() + ")" : "")
            );
        }

        List<Appointment> appts = appointmentRepository.findByCustomerIdWithDetails(saved.getId(), null);
        return calculateCustomerRisk(saved, appts);
    }

    @Transactional
    public NoShowAnalyticsDto updatePolicy(NoShowPolicyRequest request, CustomUserDetails actor) {
        PlatformPolicy policy = getOrCreatePolicy();
        policy.setNoShowRestrictionThreshold(request.getNoShowRestrictionThreshold());
        policy.setMaxActiveBookingsWhenRestricted(request.getMaxActiveBookingsWhenRestricted());
        policy.setEnforceActiveBookingCap(Boolean.TRUE.equals(request.getEnforceActiveBookingCap()));
        if (request.getFullRefundHoursThreshold() != null) {
            policy.setFullRefundHoursThreshold(request.getFullRefundHoursThreshold());
        }
        if (request.getLateRefundPercent() != null) {
            policy.setLateRefundPercent(request.getLateRefundPercent());
        }
        policy.setUpdatedAt(LocalDateTime.now());
        policyRepository.save(policy);

        if (auditLogService != null) {
            auditLogService.log(
                    actor,
                    "NO_SHOW_POLICY_UPDATED",
                    "POLICY",
                    policy.getId(),
                    "POL-NOSHOW",
                    "threshold=" + policy.getNoShowRestrictionThreshold()
                            + ", maxActive=" + policy.getMaxActiveBookingsWhenRestricted()
                            + ", enforce=" + policy.getEnforceActiveBookingCap()
            );
        }
        return getNoShowAnalytics();
    }
}
