package com.team9.appointment.service;

import com.team9.appointment.dto.admin.AdminAnalyticsDto;
import com.team9.appointment.dto.admin.AdminQueueDashboardDto;
import com.team9.appointment.dto.admin.AdminStatsDto;
import com.team9.appointment.dto.admin.BroadcastNotificationRequest;
import com.team9.appointment.dto.admin.CustomerRiskDto;
import com.team9.appointment.dto.admin.DailyAnalyticsDto;
import com.team9.appointment.dto.admin.ProviderLeaderboardDto;
import com.team9.appointment.dto.admin.ProviderQueueStatsDto;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.auth.UserSummaryDto;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.PaymentTransaction;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.entity.enums.PaymentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.WaitingListStatus;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.BranchRepository;
import com.team9.appointment.repository.PaymentTransactionRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.repository.WaitingListRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final ProviderRepository providerRepository;
    private final AppointmentRepository appointmentRepository;
    private final WaitingListRepository waitingListRepository;
    private final ProviderService providerService;
    private final AppointmentService appointmentService;
    private final NotificationService notificationService;
    private final ProviderReviewRepository reviewRepository;
    private final QueueService queueService;
    private final AuditLogService auditLogService;
    private NoShowService noShowService;
    private BranchRepository branchRepository;
    private PaymentTransactionRepository paymentTransactionRepository;

    public AdminService(
            UserRepository userRepository,
            ProviderRepository providerRepository,
            AppointmentRepository appointmentRepository,
            WaitingListRepository waitingListRepository,
            ProviderService providerService,
            AppointmentService appointmentService,
            NotificationService notificationService,
            ProviderReviewRepository reviewRepository,
            QueueService queueService,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.appointmentRepository = appointmentRepository;
        this.waitingListRepository = waitingListRepository;
        this.providerService = providerService;
        this.appointmentService = appointmentService;
        this.notificationService = notificationService;
        this.reviewRepository = reviewRepository;
        this.queueService = queueService;
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setNoShowService(NoShowService noShowService) {
        this.noShowService = noShowService;
    }

    @Autowired(required = false)
    public void setBranchRepository(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    @Autowired(required = false)
    public void setPaymentTransactionRepository(PaymentTransactionRepository paymentTransactionRepository) {
        this.paymentTransactionRepository = paymentTransactionRepository;
    }

    @Transactional(readOnly = true)
    public AdminStatsDto getDashboardStats() {
        AdminStatsDto stats = new AdminStatsDto();
        stats.setTotalUsers(userRepository.count());
        stats.setTotalCustomers(userRepository.countByRole(Role.CUSTOMER));
        stats.setTotalProviders(providerRepository.count());
        stats.setTotalAppointments(appointmentRepository.count());
        stats.setActiveQueueCount(
                appointmentRepository.countByStatusIn(QueueService.ACTIVE_QUEUE_STATUSES)
        );
        stats.setCompletedAppointments(appointmentRepository.countByStatus(AppointmentStatus.COMPLETED));
        stats.setCancelledAppointments(appointmentRepository.countByStatus(AppointmentStatus.CANCELLED));
        stats.setWaitingListCount(waitingListRepository.countByStatus(WaitingListStatus.WAITING));
        return stats;
    }

    @Transactional(readOnly = true)
    public List<UserSummaryDto> getAllUsers() {
        Map<Long, List<Appointment>> apptsByCustomer = appointmentRepository.findAllWithDetails()
                .stream()
                .collect(Collectors.groupingBy(a -> a.getCustomer().getId()));
        return userRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(u -> {
                    Long providerId = u.getRole() == Role.PROVIDER
                            ? providerRepository.findByUserId(u.getId()).map(Provider::getId).orElse(null)
                            : null;
                    UserSummaryDto dto = new UserSummaryDto(
                            u.getId(),
                            u.getFullName(),
                            u.getEmail(),
                            u.getPhone(),
                            u.getRole(),
                            u.getIsActive(),
                            providerId
                    );
                    dto.setBookingRestricted(Boolean.TRUE.equals(u.getBookingRestricted()));
                    dto.setRestrictionReason(u.getRestrictionReason());
                    dto.setProfileImageUrl(u.getProfileImageUrl());
                    if (u.getRole() == Role.CUSTOMER && noShowService != null) {
                        CustomerRiskDto risk = noShowService.calculateCustomerRisk(
                                u, apptsByCustomer.getOrDefault(u.getId(), List.of())
                        );
                        dto.setNoShowCount(risk.getNoShowCount());
                        dto.setRiskScore(risk.getRiskScore());
                        dto.setRiskLevel(risk.getRiskLevel());
                    }
                    return dto;
                })
                .toList();
    }

    @Transactional
    public UserSummaryDto toggleUserStatus(Long targetUserId, boolean isActive, Long currentAdminId) {
        if (targetUserId.equals(currentAdminId) && !isActive) {
            throw new BadRequestException("You cannot deactivate your own admin account");
        }
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setIsActive(isActive);
        User saved = userRepository.save(user);
        auditLogService.logSystem(
                "ADMIN_USER_STATUS_UPDATED",
                "USER",
                saved.getId(),
                "USR-" + saved.getId(),
                "Admin set " + saved.getEmail() + " active=" + isActive
        );
        Long providerId = saved.getRole() == Role.PROVIDER
                ? providerRepository.findByUserId(saved.getId()).map(Provider::getId).orElse(null)
                : null;
        UserSummaryDto summary = new UserSummaryDto(
                saved.getId(),
                saved.getFullName(),
                saved.getEmail(),
                saved.getPhone(),
                saved.getRole(),
                saved.getIsActive(),
                providerId
        );
        summary.setProfileImageUrl(saved.getProfileImageUrl());
        return summary;
    }

    @Transactional(readOnly = true)
    public List<ProviderResponseDto> getAllProviders() {
        return providerService.searchProviders(null, null, false);
    }

    @Transactional
    public ProviderResponseDto toggleProviderAvailability(Long providerId, boolean isAvailable) {
        Provider provider = providerRepository.findByIdWithUser(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found"));
        provider.setIsAvailable(isAvailable);
        providerRepository.save(provider);
        auditLogService.logSystem(
                "ADMIN_PROVIDER_AVAILABILITY_UPDATED",
                "PROVIDER",
                provider.getId(),
                "PRV-" + provider.getId(),
                "Admin set availability=" + isAvailable + " for " + provider.getUser().getFullName()
        );
        return providerService.getProviderById(providerId);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponseDto> getAllAppointments() {
        return appointmentRepository.findAllWithDetails()
                .stream()
                .map(appointmentService::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponseDto> monitorQueues(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return appointmentRepository.findAllActiveByDate(
                        targetDate,
                        QueueService.ACTIVE_QUEUE_STATUSES
                )
                .stream()
                .map(appointmentService::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminQueueDashboardDto getQueueDashboard(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        List<Provider> providers = providerRepository.searchProviders(null, null, false);
        List<Appointment> dayAppointments = appointmentRepository.findAllBySlotDateWithDetails(targetDate);
        Map<Long, List<Appointment>> byProvider = dayAppointments.stream()
                .collect(Collectors.groupingBy(a -> a.getProvider().getId()));

        long totalActiveQueues = 0;
        long currentlyServingCount = 0;
        long totalCheckedIn = 0;
        long completedToday = 0;
        List<Integer> waitingTimes = new ArrayList<>();
        List<ProviderQueueStatsDto> providerStats = new ArrayList<>();

        for (Provider p : providers) {
            List<Appointment> provAll = byProvider.getOrDefault(p.getId(), List.of());
            List<Appointment> provActive = queueService.sortQueue(
                    provAll.stream()
                            .filter(a -> QueueService.ACTIVE_QUEUE_STATUSES.contains(a.getStatus()))
                            .toList()
            );
            int effectiveAvg = queueService.computeEffectiveServiceMinutes(p);

            int checkedIn = (int) provActive.stream()
                    .filter(a -> QueueService.isCheckedInOrWaiting(a.getStatus()))
                    .count();
            int completed = (int) provAll.stream()
                    .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
                    .count();
            Appointment servingAppt = provActive.stream()
                    .filter(a -> QueueService.isServingStatus(a.getStatus()))
                    .findFirst()
                    .orElse(null);

            if (!provActive.isEmpty()) {
                totalActiveQueues++;
            }
            if (servingAppt != null) {
                currentlyServingCount++;
            }
            totalCheckedIn += checkedIn;
            completedToday += completed;

            for (int i = 0; i < provActive.size(); i++) {
                if (!QueueService.isServingStatus(provActive.get(i).getStatus())) {
                    waitingTimes.add(queueService.computeEstimatedWaitMinutes(provActive, i, effectiveAvg));
                }
            }

            int tailWait = provActive.isEmpty()
                    ? 0
                    : queueService.computeEstimatedWaitMinutes(provActive, provActive.size() - 1, effectiveAvg);

            ProviderQueueStatsDto stat = new ProviderQueueStatsDto();
            stat.setProviderId(p.getId());
            stat.setProviderName(p.getUser().getFullName());
            stat.setSpecialization(p.getSpecialization());
            stat.setAvailable(Boolean.TRUE.equals(p.getIsAvailable()));
            stat.setActiveQueueCount(provActive.size());
            stat.setCheckedInCount(checkedIn);
            stat.setCurrentlyServingToken(servingAppt != null ? servingAppt.getTokenNumber() : null);
            stat.setCurrentlyServingTokenCode(servingAppt != null
                    ? QueueService.formatTokenCode(servingAppt.getTokenNumber()) : null);
            stat.setCompletedToday(completed);
            stat.setEffectiveServiceMinutes(effectiveAvg);
            stat.setEstimatedQueueWaitMinutes(tailWait);
            providerStats.add(stat);
        }

        double avgWait = waitingTimes.isEmpty()
                ? 0.0
                : Math.round(waitingTimes.stream().mapToInt(Integer::intValue).average().orElse(0.0) * 10.0) / 10.0;

        AdminQueueDashboardDto dashboard = new AdminQueueDashboardDto();
        dashboard.setTotalActiveQueues(totalActiveQueues);
        dashboard.setCurrentlyServingCount(currentlyServingCount);
        dashboard.setTotalCheckedIn(totalCheckedIn);
        dashboard.setCompletedToday(completedToday);
        dashboard.setAverageWaitingMinutes(avgWait);
        dashboard.setLastUpdatedAt(LocalDateTime.now());
        dashboard.setProviderStats(providerStats);
        return dashboard;
    }

    @Transactional(readOnly = true)
    public List<DailyAnalyticsDto> getWeeklyAnalytics() {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(6);
        List<Appointment> recent = appointmentRepository.findBySlotDateBetween(startDate, endDate);
        Map<LocalDate, List<Appointment>> grouped = recent.stream()
                .collect(Collectors.groupingBy(a -> a.getTimeSlot().getSlotDate()));

        List<DailyAnalyticsDto> result = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate day = startDate.plusDays(i);
            List<Appointment> dayList = grouped.getOrDefault(day, List.of());
            long total = dayList.size();
            long completed = dayList.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
            long cancelled = dayList.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).count();
            result.add(new DailyAnalyticsDto(day, total, completed, cancelled));
        }
        return result;
    }

    @Transactional
    public int broadcastNotification(BroadcastNotificationRequest request) {
        List<User> recipients = request.getTargetRole() != null
                ? userRepository.findByRole(request.getTargetRole())
                : userRepository.findAll();

        int sentCount = 0;
        for (User user : recipients) {
            if (Boolean.TRUE.equals(user.getIsActive())) {
                notificationService.sendNotification(
                        user,
                        request.getTitle().trim(),
                        request.getMessage().trim(),
                        NotificationType.REMINDER,
                        null
                );
                sentCount++;
            }
        }
        auditLogService.logSystem(
                "ADMIN_BROADCAST",
                "NOTIFICATION",
                null,
                "BROADCAST",
                "Broadcast '" + request.getTitle().trim() + "' sent to " + sentCount + " users"
        );
        return sentCount;
    }

    @Transactional(readOnly = true)
    public AdminAnalyticsDto getAdvancedAnalytics(LocalDate startDate, LocalDate endDate, Long providerId) {
        LocalDate today = LocalDate.now();
        LocalDate rangeEnd = endDate != null ? endDate : today;
        LocalDate rangeStart = startDate != null ? startDate : rangeEnd.minusDays(29);

        List<Appointment> allAppointments = appointmentRepository.findAllWithDetails();
        List<Appointment> filtered = allAppointments.stream()
                .filter(a -> providerId == null || a.getProvider().getId().equals(providerId))
                .filter(a -> {
                    LocalDate d = a.getTimeSlot().getSlotDate();
                    return !d.isBefore(rangeStart) && !d.isAfter(rangeEnd);
                })
                .toList();

        long daily = filtered.stream().filter(a -> a.getTimeSlot().getSlotDate().equals(today)).count();
        long weekly = filtered.stream().filter(a -> !a.getTimeSlot().getSlotDate().isBefore(today.minusDays(6))).count();
        long monthly = filtered.stream().filter(a -> !a.getTimeSlot().getSlotDate().isBefore(today.minusDays(29))).count();

        long total = filtered.size();
        long completed = filtered.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
        long cancelled = filtered.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).count();
        long noShow = filtered.stream().filter(a -> a.getStatus() == AppointmentStatus.NO_SHOW).count();

        double completionPct = total > 0 ? Math.round((completed * 1000.0) / total) / 10.0 : 0.0;
        double noShowPct = total > 0 ? Math.round((noShow * 1000.0) / total) / 10.0 : 0.0;

        // Average real waiting time from checkedInAt -> startedAt/completedAt
        List<Long> waitSamples = filtered.stream()
                .filter(a -> a.getCheckedInAt() != null && (a.getStartedAt() != null || a.getCompletedAt() != null))
                .map(a -> Duration.between(
                        a.getCheckedInAt(),
                        a.getStartedAt() != null ? a.getStartedAt() : a.getCompletedAt()
                ).toMinutes())
                .filter(m -> m >= 0 && m <= 240)
                .toList();
        double avgWait = waitSamples.isEmpty()
                ? getQueueDashboard(today).getAverageWaitingMinutes()
                : Math.round(waitSamples.stream().mapToLong(Long::longValue).average().orElse(0.0) * 10.0) / 10.0;

        // Peak booking hours
        Map<Integer, Long> hourBuckets = new LinkedHashMap<>();
        for (Appointment a : filtered) {
            int hr = a.getTimeSlot().getStartTime().getHour();
            hourBuckets.merge(hr, 1L, Long::sum);
        }
        List<AdminAnalyticsDto.PeakHourDto> peakHours = hourBuckets.entrySet().stream()
                .map(e -> new AdminAnalyticsDto.PeakHourDto(
                        e.getKey(),
                        String.format("%02d:00 – %02d:59", e.getKey(), e.getKey()),
                        e.getValue()
                ))
                .sorted(Comparator.comparingLong(AdminAnalyticsDto.PeakHourDto::getBookingCount).reversed())
                .toList();

        // Provider performance
        List<Provider> allProviders = providerRepository.searchProviders(null, null, false);
        Map<Long, List<Appointment>> apptsByProv = filtered.stream()
                .collect(Collectors.groupingBy(a -> a.getProvider().getId()));
        List<AdminAnalyticsDto.ProviderPerformanceDto> perfList = new ArrayList<>();
        for (Provider p : allProviders) {
            if (providerId != null && !p.getId().equals(providerId)) continue;
            List<Appointment> list = apptsByProv.getOrDefault(p.getId(), List.of());
            long pTotal = list.size();
            long pComp = list.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
            long pCanc = list.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).count();
            long pNoShow = list.stream().filter(a -> a.getStatus() == AppointmentStatus.NO_SHOW).count();

            AdminAnalyticsDto.ProviderPerformanceDto pp = new AdminAnalyticsDto.ProviderPerformanceDto();
            pp.setProviderId(p.getId());
            pp.setProviderName(p.getUser().getFullName());
            pp.setSpecialization(p.getSpecialization());
            pp.setTotalAppointments(pTotal);
            pp.setCompletedAppointments(pComp);
            pp.setCancelledAppointments(pCanc);
            pp.setNoShowAppointments(pNoShow);
            pp.setCompletionRate(pTotal > 0 ? Math.round((pComp * 1000.0) / pTotal) / 10.0 : 0.0);
            Double avg = reviewRepository.findAverageRatingByProviderId(p.getId());
            pp.setAverageRating(avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0);
            pp.setAvgServiceMinutes(queueService.computeEffectiveServiceMinutes(p));
            perfList.add(pp);
        }
        perfList.sort(Comparator.comparingLong(AdminAnalyticsDto.ProviderPerformanceDto::getTotalAppointments).reversed());

        // Daily trend across selected dates (cap to max 31 recent days for chart)
        LocalDate chartStart = rangeEnd.minusDays(Math.min(13, Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(rangeStart, rangeEnd))));
        Map<LocalDate, List<Appointment>> groupedByDay = filtered.stream()
                .collect(Collectors.groupingBy(a -> a.getTimeSlot().getSlotDate()));
        List<DailyAnalyticsDto> trend = new ArrayList<>();
        LocalDate cur = chartStart;
        while (!cur.isAfter(rangeEnd)) {
            List<Appointment> dayList = groupedByDay.getOrDefault(cur, List.of());
            trend.add(new DailyAnalyticsDto(
                    cur,
                    dayList.size(),
                    dayList.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count(),
                    dayList.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).count()
            ));
            cur = cur.plusDays(1);
        }

        AdminAnalyticsDto dto = new AdminAnalyticsDto();
        dto.setTotalRegisteredUsers(userRepository.count());
        dto.setTotalProviders(providerRepository.count());

        long branchCount = branchRepository != null ? Math.max(1, branchRepository.count()) : 1;
        dto.setTotalBranches(branchCount);

        List<PaymentTransaction> successPayments = paymentTransactionRepository != null
                ? paymentTransactionRepository.findByStatus(PaymentStatus.SUCCESS)
                : List.of();
        BigDecimal totalRev = successPayments.stream()
                .map(PaymentTransaction::getAmount)
                .filter(a -> a != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        dto.setTotalRevenue(totalRev);
        dto.setSuccessfulPaymentsCount(successPayments.size());

        List<AdminAnalyticsDto.BranchPerformanceDto> branchPerf = new ArrayList<>();
        if (branchRepository != null) {
            for (Branch b : branchRepository.findAll()) {
                List<Appointment> branchAppts = filtered.stream()
                        .filter(a -> {
                            Branch eff = a.getBranch() != null ? a.getBranch() : a.getProvider().getBranch();
                            return eff != null && eff.getId().equals(b.getId());
                        })
                        .toList();
                BigDecimal bRev = successPayments.stream()
                        .filter(tx -> {
                            Branch eff = tx.getAppointment().getBranch() != null
                                    ? tx.getAppointment().getBranch()
                                    : tx.getProvider().getBranch();
                            return eff != null && eff.getId().equals(b.getId());
                        })
                        .map(PaymentTransaction::getAmount)
                        .filter(a -> a != null)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                AdminAnalyticsDto.BranchPerformanceDto bp = new AdminAnalyticsDto.BranchPerformanceDto();
                bp.setBranchId(b.getId());
                bp.setBranchName(b.getName());
                bp.setCity(b.getCity());
                bp.setProviderCount(providerRepository.countByBranchId(b.getId()));
                bp.setTotalAppointments(branchAppts.size());
                bp.setCompletedAppointments(
                        branchAppts.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count()
                );
                bp.setRevenue(bRev);
                branchPerf.add(bp);
            }
        }
        dto.setBranchPerformance(branchPerf);

        dto.setTotalAppointments(total);
        dto.setDailyBookings(daily);
        dto.setWeeklyBookings(weekly);
        dto.setMonthlyBookings(monthly);
        dto.setCompletedAppointments(completed);
        dto.setCancelledAppointments(cancelled);
        dto.setNoShowAppointments(noShow);
        dto.setCompletionPercentage(completionPct);
        dto.setNoShowPercentage(noShowPct);
        dto.setAverageWaitingMinutes(avgWait);
        dto.setPeakBookingHours(peakHours);
        dto.setProviderPerformance(perfList);
        dto.setDailyTrend(trend);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<ProviderLeaderboardDto> getProviderLeaderboard() {
        List<Provider> providers = providerRepository.searchProviders(null, null, false);
        return providers.stream()
                .map(p -> {
                    ProviderLeaderboardDto dto = new ProviderLeaderboardDto();
                    dto.setProviderId(p.getId());
                    dto.setProviderName(p.getUser().getFullName());
                    dto.setSpecialization(p.getSpecialization());
                    dto.setTotalAppointments(appointmentRepository.countByProviderId(p.getId()));
                    dto.setCompletedAppointments(
                            appointmentRepository.countByProviderIdAndStatus(p.getId(), AppointmentStatus.COMPLETED)
                    );
                    Double avg = reviewRepository.findAverageRatingByProviderId(p.getId());
                    dto.setAverageRating(avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0);
                    dto.setReviewCount(reviewRepository.countByProviderId(p.getId()));
                    return dto;
                })
                .sorted(Comparator
                        .comparingLong(ProviderLeaderboardDto::getCompletedAppointments).reversed()
                        .thenComparingDouble(ProviderLeaderboardDto::getAverageRating).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponseDto> getPriorityQueueMonitoring(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return appointmentRepository.findAllActiveByDate(targetDate, QueueService.ACTIVE_QUEUE_STATUSES)
                .stream()
                .filter(a -> a.getQueuePriority() != com.team9.appointment.entity.enums.QueuePriority.NORMAL)
                .map(appointmentService::toDto)
                .toList();
    }
}
