package com.team9.appointment.service;

import com.team9.appointment.dto.intelligence.CrowdOverviewDto;
import com.team9.appointment.dto.intelligence.DigitalQueueTwinDto;
import com.team9.appointment.dto.intelligence.ProviderCrowdInsightDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.BranchRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Statistical predictive engine for Smart Crowd Prediction and Smart Provider Workload Balancing.
 * Uses real Appointment, TimeSlot, Provider, and Branch database records without hardcoded fake streams.
 */
@Service
public class PredictiveIntelligenceService {

    private static final int[][] WINDOWS = {
        {9, 11}, {11, 13}, {13, 15}, {15, 17}, {17, 19}
    };

    private static final List<AppointmentStatus> ACTIVE_QUEUE = QueueService.ACTIVE_QUEUE_STATUSES;

    private final ProviderRepository providerRepository;
    private final AppointmentRepository appointmentRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final BranchRepository branchRepository;
    private final QueueService queueService;

    public PredictiveIntelligenceService(
            ProviderRepository providerRepository,
            AppointmentRepository appointmentRepository,
            TimeSlotRepository timeSlotRepository,
            BranchRepository branchRepository,
            QueueService queueService
    ) {
        this.providerRepository = providerRepository;
        this.appointmentRepository = appointmentRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.branchRepository = branchRepository;
        this.queueService = queueService;
    }

    @Transactional(readOnly = true)
    public List<ProviderCrowdInsightDto> getProviderCrowdAndWorkloadInsights(
            LocalDate date,
            Long branchId,
            String department
    ) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        LocalDate historyStart = targetDate.minusDays(30);

        List<Provider> providers = branchId != null
                ? providerRepository.searchProvidersByBranch(null, department, branchId, false)
                : providerRepository.searchProviders(null, department, false);

        List<Appointment> history = appointmentRepository.findBySlotDateBetween(historyStart, targetDate);
        List<Appointment> targetDayAppts = appointmentRepository.findAllBySlotDateWithDetails(targetDate);

        Map<Long, List<Appointment>> historyByProvider = history.stream()
                .filter(a -> a.getProvider() != null)
                .collect(Collectors.groupingBy(a -> a.getProvider().getId()));

        Map<Long, List<Appointment>> dayApptsByProvider = targetDayAppts.stream()
                .filter(a -> a.getProvider() != null)
                .collect(Collectors.groupingBy(a -> a.getProvider().getId()));

        List<ProviderCrowdInsightDto> insights = new ArrayList<>();
        for (Provider provider : providers) {
            insights.add(buildProviderInsight(
                    provider,
                    targetDate,
                    historyByProvider.getOrDefault(provider.getId(), List.of()),
                    dayApptsByProvider.getOrDefault(provider.getId(), List.of())
            ));
        }

        // Compute strict same-specialization / compatible-schedule alternative provider recommendations
        for (ProviderCrowdInsightDto dto : insights) {
            if ("HIGH".equals(dto.getWorkloadLevel()) || "MODERATE".equals(dto.getWorkloadLevel())
                    || !Boolean.TRUE.equals(dto.getIsAvailable())) {
                ProviderCrowdInsightDto bestAlt = findBalancedAlternative(dto, insights);
                if (bestAlt != null) {
                    dto.setRecommendedAlternativeProviderId(bestAlt.getProviderId());
                    dto.setRecommendedAlternativeProviderName(bestAlt.getProviderName());
                    dto.setAlternativeReason(String.format(
                            "%s (%s) has %s workload (%d today, ~%d min wait, %d open slots).",
                            bestAlt.getProviderName(),
                            bestAlt.getSpecialization(),
                            bestAlt.getWorkloadLevel().toLowerCase(Locale.ROOT),
                            bestAlt.getTodayAppointments(),
                            bestAlt.getPredictedWaitMinutes(),
                            bestAlt.getOpenUpcomingSlots()
                    ));
                }
            }
        }
        return insights;
    }

    @Transactional(readOnly = true)
    public CrowdOverviewDto getCrowdAndWorkloadOverview(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        List<ProviderCrowdInsightDto> providerInsights = getProviderCrowdAndWorkloadInsights(targetDate, null, null);

        LocalDate historyStart = targetDate.minusDays(30);
        List<Appointment> history = appointmentRepository.findBySlotDateBetween(historyStart, targetDate);
        Map<DayOfWeek, Long> histByDow = history.stream()
                .filter(a -> a.getTimeSlot() != null && a.getStatus() != AppointmentStatus.CANCELLED)
                .collect(Collectors.groupingBy(a -> a.getTimeSlot().getSlotDate().getDayOfWeek(), Collectors.counting()));

        List<Provider> allProviders = providerRepository.searchProviders(null, null, false);
        int dailyOpenSlotBaseline = Math.max(10, allProviders.size() * 8);

        // 7-day daily crowd forecast
        List<CrowdOverviewDto.DayCrowdForecast> dailyForecast = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate d = targetDate.plusDays(i);
            List<Appointment> actualDay = appointmentRepository.findAllBySlotDateWithDetails(d);
            int actualActive = (int) actualDay.stream()
                    .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                    .count();
            int daySlotsCapacity = allProviders.stream()
                    .mapToInt(p -> timeSlotRepository.findByProviderIdAndSlotDateOrderByStartTimeAsc(p.getId(), d)
                            .stream()
                            .filter(s -> s.getStatus() != SlotStatus.BLOCKED)
                            .mapToInt(TimeSlot::getMaxCapacity)
                            .sum())
                    .sum();
            int cap = daySlotsCapacity > 0 ? daySlotsCapacity : dailyOpenSlotBaseline;

            long histDowCount = histByDow.getOrDefault(d.getDayOfWeek(), 0L);
            int histWeeklyAvg = (int) Math.round(histDowCount / 4.0);
            int predictedBookings = Math.max(actualActive, (int) Math.round(0.6 * actualActive + 0.4 * histWeeklyAvg));
            double ratio = cap > 0 ? (double) predictedBookings / cap : 0.0;

            CrowdOverviewDto.DayCrowdForecast dayDto = new CrowdOverviewDto.DayCrowdForecast();
            dayDto.setDate(d);
            dayDto.setDayName(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            dayDto.setActualBookedCount(actualActive);
            dayDto.setOpenCapacity(Math.max(0, cap - actualActive));
            dayDto.setPredictedBookings(predictedBookings);
            dayDto.setPredictedLevel(classifyLevel(ratio, predictedBookings));
            dailyForecast.add(dayDto);
        }

        // Aggregated hourly peak forecast across all providers
        List<ProviderCrowdInsightDto.HourlyCrowdWindow> hourlyPeakForecast = new ArrayList<>();
        for (int[] w : WINDOWS) {
            int startH = w[0];
            int endH = w[1];
            int histCount = 0;
            int occSum = 0;
            int actualSum = 0;
            for (ProviderCrowdInsightDto p : providerInsights) {
                for (ProviderCrowdInsightDto.HourlyCrowdWindow hw : p.getHourlyWindows()) {
                    if (hw.getStartHour() == startH) {
                        histCount += hw.getHistoricalBookings();
                        occSum += hw.getOccupancyPct();
                        actualSum += hw.getActualBookedForDate();
                    }
                }
            }
            int avgOcc = providerInsights.isEmpty() ? 0 : Math.round((float) occSum / providerInsights.size());
            ProviderCrowdInsightDto.HourlyCrowdWindow agg = new ProviderCrowdInsightDto.HourlyCrowdWindow();
            agg.setWindowLabel(formatWindowLabel(startH, endH));
            agg.setStartHour(startH);
            agg.setEndHour(endH);
            agg.setHistoricalBookings(histCount);
            agg.setActualBookedForDate(actualSum);
            agg.setOccupancyPct(avgOcc);
            agg.setExpectedCrowd(classifyWindowCrowd(avgOcc, histCount + actualSum));
            hourlyPeakForecast.add(agg);
        }

        // Branch-wise demand summary
        List<Branch> branches = branchRepository.searchBranches(null, true);
        List<CrowdOverviewDto.BranchDemandDto> branchDemand = new ArrayList<>();
        for (Branch b : branches) {
            List<ProviderCrowdInsightDto> branchProviders = providerInsights.stream()
                    .filter(p -> b.getId().equals(p.getBranchId()))
                    .toList();
            int actualToday = branchProviders.stream().mapToInt(ProviderCrowdInsightDto::getTodayAppointments).sum();
            int activeQ = branchProviders.stream().mapToInt(ProviderCrowdInsightDto::getActiveQueueSize).sum();
            int maxCap = Math.max(1, branchProviders.stream().mapToInt(ProviderCrowdInsightDto::getMaxDailyAppointments).sum());
            int utilPct = Math.min(100, Math.round((float) (actualToday * 100) / maxCap));

            CrowdOverviewDto.BranchDemandDto bd = new CrowdOverviewDto.BranchDemandDto();
            bd.setBranchId(b.getId());
            bd.setBranchName(b.getName());
            bd.setCity(b.getCity());
            bd.setActualAppointmentsToday(actualToday);
            bd.setActiveQueueNow(activeQ);
            bd.setUtilizationPct(utilPct);
            bd.setPredictedCrowdLevel(utilPct >= 70 || activeQ >= 8 ? "HIGH" : (utilPct >= 35 || activeQ >= 4 ? "MODERATE" : "LOW"));
            branchDemand.add(bd);
        }

        // Admin Workload Balancing recommendations (non-intrusive suggestions)
        List<CrowdOverviewDto.WorkloadRecommendation> workloadRecs = providerInsights.stream()
                .filter(p -> p.getRecommendedAlternativeProviderId() != null)
                .map(p -> {
                    ProviderCrowdInsightDto alt = providerInsights.stream()
                            .filter(c -> c.getProviderId().equals(p.getRecommendedAlternativeProviderId()))
                            .findFirst()
                            .orElse(null);
                    CrowdOverviewDto.WorkloadRecommendation rec = new CrowdOverviewDto.WorkloadRecommendation();
                    rec.setOverloadedProviderId(p.getProviderId());
                    rec.setOverloadedProviderName(p.getProviderName());
                    rec.setSpecialization(p.getSpecialization());
                    rec.setDepartmentOrCategory(p.getDepartmentOrCategory());
                    rec.setOverloadedQueueCount(p.getTodayAppointments());
                    rec.setOverloadedCapacityPct(p.getWorkloadPct());
                    rec.setSuggestedProviderId(p.getRecommendedAlternativeProviderId());
                    rec.setSuggestedProviderName(p.getRecommendedAlternativeProviderName());
                    rec.setSuggestedQueueCount(alt != null ? alt.getTodayAppointments() : 0);
                    rec.setSuggestedOpenSlots(alt != null ? alt.getOpenUpcomingSlots() : 0);
                    rec.setRecommendationText(p.getAlternativeReason());
                    return rec;
                })
                .toList();

        CrowdOverviewDto overview = new CrowdOverviewDto();
        overview.setTargetDate(targetDate);
        overview.setHistoricalSampleSize(history.size());
        overview.setForecastDisclaimer(
                "Predictive metrics combine actual booked counts with 30-day database attendance & cancellation patterns. Confirmed appointments are never auto-reassigned."
        );
        overview.setDailyForecast(dailyForecast);
        overview.setHourlyPeakForecast(hourlyPeakForecast);
        overview.setBranchDemand(branchDemand);
        overview.setWorkloadRecommendations(workloadRecs);
        overview.setProviderInsights(providerInsights);
        return overview;
    }

    @Transactional(readOnly = true)
    public DigitalQueueTwinDto getDigitalQueueTwin(LocalDate date, Long branchId) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        List<Provider> providers = branchId != null
                ? providerRepository.searchProvidersByBranch(null, null, branchId, false)
                : providerRepository.searchProviders(null, null, false);

        List<DigitalQueueTwinDto.ProviderQueueLane> lanes = new ArrayList<>();
        int activeQueues = 0;
        int totalWaiting = 0;
        int totalServing = 0;
        int availableCount = 0;
        int busyCount = 0;
        int waitSum = 0;

        for (Provider provider : providers) {
            List<Appointment> sorted = queueService.sortQueue(
                    appointmentRepository.findByProviderAndDateAndStatusIn(
                            provider.getId(), targetDate, ACTIVE_QUEUE
                    )
            );
            int effectiveAvg = queueService.computeEffectiveServiceMinutes(provider);
            Appointment serving = sorted.stream()
                    .filter(a -> QueueService.isServingStatus(a.getStatus()))
                    .findFirst()
                    .orElse(null);
            List<Appointment> waitingList = sorted.stream()
                    .filter(a -> !QueueService.isServingStatus(a.getStatus()))
                    .toList();

            List<String> waitingTokens = waitingList.stream()
                    .map(a -> QueueService.formatTokenCode(a.getTokenNumber()))
                    .toList();
            String servingCode = serving != null ? QueueService.formatTokenCode(serving.getTokenNumber()) : null;
            String nextCode = !waitingTokens.isEmpty() ? waitingTokens.get(0) : null;

            int maxCap = provider.getMaxDailyAppointments() != null && provider.getMaxDailyAppointments() > 0
                    ? provider.getMaxDailyAppointments()
                    : 40;
            int occPct = Math.min(100, Math.round((sorted.size() * 100.0f) / maxCap));
            String congestion = waitingList.size() >= 5 || occPct >= 70
                    ? "HIGH"
                    : (waitingList.size() >= 2 || occPct >= 35 ? "MODERATE" : "LOW");

            String opState;
            if (!Boolean.TRUE.equals(provider.getIsAvailable())) {
                opState = "PAUSED";
            } else if (serving != null) {
                opState = "SERVING";
                busyCount++;
                totalServing++;
            } else if (!waitingList.isEmpty()) {
                opState = "WAITING_READY";
                availableCount++;
            } else {
                opState = "IDLE";
                availableCount++;
            }

            if (!sorted.isEmpty()) {
                activeQueues++;
            }
            totalWaiting += waitingList.size();
            int laneWait = waitingList.size() * effectiveAvg;
            waitSum += laneWait;

            String announcement;
            if (servingCode != null && nextCode != null) {
                announcement = "Now Serving " + servingCode + " • Next Up: " + nextCode + " (" + provider.getUser().getFullName() + ")";
            } else if (servingCode != null) {
                announcement = "Now Serving " + servingCode + " (" + provider.getUser().getFullName() + ")";
            } else if (nextCode != null) {
                announcement = "Next Ready: " + nextCode + " (" + provider.getUser().getFullName() + ")";
            } else {
                announcement = "No active queue entries for " + provider.getUser().getFullName();
            }

            DigitalQueueTwinDto.ProviderQueueLane lane = new DigitalQueueTwinDto.ProviderQueueLane();
            lane.setProviderId(provider.getId());
            lane.setProviderName(provider.getUser().getFullName());
            lane.setSpecialization(provider.getSpecialization());
            lane.setBranchId(provider.getBranch() != null ? provider.getBranch().getId() : null);
            lane.setBranchName(provider.getBranch() != null ? provider.getBranch().getName() : provider.getClinicOrLocation());
            lane.setBranchCity(provider.getBranch() != null ? provider.getBranch().getCity() : null);
            lane.setIsAvailable(provider.getIsAvailable());
            lane.setOperationalState(opState);
            lane.setCurrentlyServingTokenCode(servingCode);
            lane.setNextTokenCode(nextCode);
            lane.setWaitingTokenCodes(waitingTokens);
            lane.setWaitingCount(waitingList.size());
            lane.setTotalActiveInLane(sorted.size());
            lane.setEffectiveServiceMinutes(effectiveAvg);
            lane.setEstimatedLaneWaitMinutes(laneWait);
            lane.setCongestionLevel(congestion);
            lane.setOccupancyPct(occPct);
            lane.setAnnouncementText(announcement);
            lanes.add(lane);
        }

        // Compute predicted peak window from real overview windows
        String peakWindow = "11 AM – 1 PM";
        CrowdOverviewDto overview = getCrowdAndWorkloadOverview(targetDate);
        if (overview.getHourlyPeakForecast() != null && !overview.getHourlyPeakForecast().isEmpty()) {
            peakWindow = overview.getHourlyPeakForecast().stream()
                    .max(Comparator.comparingInt(ProviderCrowdInsightDto.HourlyCrowdWindow::getOccupancyPct)
                            .thenComparingInt(ProviderCrowdInsightDto.HourlyCrowdWindow::getHistoricalBookings))
                    .map(ProviderCrowdInsightDto.HourlyCrowdWindow::getWindowLabel)
                    .orElse("11 AM – 1 PM");
        }

        long highCongestionLanes = lanes.stream().filter(l -> "HIGH".equals(l.getCongestionLevel())).count();
        String overallCongestion = highCongestionLanes > 0 || totalWaiting >= 12
                ? "HIGH"
                : (totalWaiting >= 5 ? "MODERATE" : "LOW");

        DigitalQueueTwinDto twin = new DigitalQueueTwinDto();
        twin.setDate(targetDate);
        twin.setActiveQueuesCount(activeQueues);
        twin.setTotalWaitingUsers(totalWaiting);
        twin.setCurrentlyServingCount(totalServing);
        twin.setAvailableProvidersCount(availableCount);
        twin.setBusyProvidersCount(busyCount);
        twin.setAverageWaitMinutes(lanes.isEmpty() ? 0 : Math.round((float) waitSum / lanes.size()));
        twin.setOverallCongestion(overallCongestion);
        twin.setPredictedPeakWindow(peakWindow);
        twin.setLastUpdatedAt(LocalDateTime.now());
        twin.setLanes(lanes);
        return twin;
    }

    private ProviderCrowdInsightDto buildProviderInsight(
            Provider provider,
            LocalDate targetDate,
            List<Appointment> history,
            List<Appointment> dayAppts
    ) {
        List<TimeSlot> daySlots = timeSlotRepository.findByProviderIdAndSlotDateOrderByStartTimeAsc(provider.getId(), targetDate);
        long openUpcoming = timeSlotRepository.countByProviderIdAndSlotDateGreaterThanEqualAndStatus(
                provider.getId(), targetDate, SlotStatus.AVAILABLE
        );

        int activeQueue = (int) dayAppts.stream()
                .filter(a -> ACTIVE_QUEUE.contains(a.getStatus()))
                .count();
        int nonCancelledDay = (int) dayAppts.stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .count();
        int noShowsHistory = (int) history.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.NO_SHOW)
                .count();
        double noShowPenalty = history.size() >= 5 ? Math.max(0.85, 1.0 - (0.3 * ((double) noShowsHistory / history.size()))) : 1.0;

        int maxDaily = provider.getMaxDailyAppointments() != null && provider.getMaxDailyAppointments() > 0
                ? provider.getMaxDailyAppointments()
                : 40;
        int workloadPct = Math.min(100, (int) Math.round((nonCancelledDay * 100.0) / Math.max(1, maxDaily)));
        String workloadLevel = !Boolean.TRUE.equals(provider.getIsAvailable())
                ? "UNAVAILABLE"
                : (workloadPct >= 70 || activeQueue >= 6 ? "HIGH" : (workloadPct >= 35 || activeQueue >= 3 ? "MODERATE" : "LOW"));

        int effectiveAvg = queueService.computeEffectiveServiceMinutes(provider);
        int predictedWait = Boolean.TRUE.equals(provider.getIsAvailable())
                ? (int) Math.round(activeQueue * effectiveAvg * noShowPenalty)
                : 0;

        int totalSlotCap = daySlots.stream().filter(s -> s.getStatus() != SlotStatus.BLOCKED).mapToInt(TimeSlot::getMaxCapacity).sum();
        int totalSlotBooked = daySlots.stream().filter(s -> s.getStatus() != SlotStatus.BLOCKED).mapToInt(TimeSlot::getBookedCount).sum();
        int occScore = totalSlotCap > 0 ? Math.min(100, Math.round((totalSlotBooked * 100.0f) / totalSlotCap)) : workloadPct;
        int crowdScore = Math.min(100, Math.max(occScore, workloadPct));
        String expectedCrowd = crowdScore >= 70 || activeQueue >= 6 ? "HIGH"
                : (crowdScore >= 35 || activeQueue >= 3 ? "MODERATE" : "LOW");

        // Build hourly crowd windows combining historical bookings & actual target-date slot occupancy
        Map<Integer, Integer> histHourCounts = new HashMap<>();
        for (Appointment a : history) {
            if (a.getStatus() == AppointmentStatus.CANCELLED || a.getTimeSlot() == null || a.getTimeSlot().getStartTime() == null) {
                continue;
            }
            int h = a.getTimeSlot().getStartTime().getHour();
            histHourCounts.merge(h, 1, Integer::sum);
        }

        List<ProviderCrowdInsightDto.HourlyCrowdWindow> windows = new ArrayList<>();
        ProviderCrowdInsightDto.HourlyCrowdWindow quietestWindow = null;
        for (int[] w : WINDOWS) {
            int startH = w[0];
            int endH = w[1];
            if (provider.getWorkEndTime() != null && startH >= provider.getWorkEndTime().getHour()) {
                continue;
            }
            if (provider.getWorkStartTime() != null && endH <= provider.getWorkStartTime().getHour()) {
                continue;
            }
            int histSum = 0;
            for (int h = startH; h < endH; h++) {
                histSum += histHourCounts.getOrDefault(h, 0);
            }
            List<TimeSlot> winSlots = daySlots.stream()
                    .filter(s -> s.getStartTime() != null && s.getStartTime().getHour() >= startH && s.getStartTime().getHour() < endH)
                    .toList();
            int winCap = winSlots.stream().mapToInt(TimeSlot::getMaxCapacity).sum();
            int winBooked = winSlots.stream().mapToInt(TimeSlot::getBookedCount).sum();
            int winOccPct = winCap > 0 ? Math.min(100, Math.round((winBooked * 100.0f) / winCap)) : Math.min(80, histSum * 8);

            ProviderCrowdInsightDto.HourlyCrowdWindow hw = new ProviderCrowdInsightDto.HourlyCrowdWindow();
            hw.setWindowLabel(formatWindowLabel(startH, endH));
            hw.setStartHour(startH);
            hw.setEndHour(endH);
            hw.setHistoricalBookings(histSum);
            hw.setActualBookedForDate(winBooked);
            hw.setOccupancyPct(winOccPct);
            hw.setExpectedCrowd(classifyWindowCrowd(winOccPct, histSum + winBooked));
            windows.add(hw);

            if (quietestWindow == null || hw.getOccupancyPct() < quietestWindow.getOccupancyPct()) {
                quietestWindow = hw;
            }
        }

        ProviderCrowdInsightDto dto = new ProviderCrowdInsightDto();
        dto.setProviderId(provider.getId());
        dto.setProviderName(provider.getUser().getFullName());
        dto.setSpecialization(provider.getSpecialization());
        dto.setDepartmentOrCategory(provider.getDepartmentOrCategory());
        dto.setBranchId(provider.getBranch() != null ? provider.getBranch().getId() : null);
        dto.setBranchName(provider.getBranch() != null ? provider.getBranch().getName() : provider.getClinicOrLocation());
        dto.setIsAvailable(provider.getIsAvailable());
        dto.setAvgServiceMinutes(provider.getAvgServiceMinutes());
        dto.setEffectiveServiceMinutes(effectiveAvg);
        dto.setExpectedCrowdLevel(expectedCrowd);
        dto.setCrowdScore(crowdScore);
        dto.setPredictedWaitMinutes(predictedWait);
        dto.setHourlyWindows(windows);
        dto.setLessCrowdedRecommendation(
                quietestWindow != null
                        ? "Quietest hours: " + quietestWindow.getWindowLabel() + " (" + quietestWindow.getExpectedCrowd() + " crowd)"
                        : "Check open calendar slots for off-peak hours"
        );
        dto.setActiveQueueSize(activeQueue);
        dto.setTodayAppointments(nonCancelledDay);
        dto.setMaxDailyAppointments(maxDaily);
        dto.setOpenUpcomingSlots(openUpcoming);
        dto.setWorkloadLevel(workloadLevel);
        dto.setWorkloadPct(workloadPct);
        return dto;
    }

    private ProviderCrowdInsightDto findBalancedAlternative(
            ProviderCrowdInsightDto overloaded,
            List<ProviderCrowdInsightDto> all
    ) {
        return all.stream()
                .filter(c -> !c.getProviderId().equals(overloaded.getProviderId()))
                .filter(c -> Boolean.TRUE.equals(c.getIsAvailable()))
                .filter(c -> c.getOpenUpcomingSlots() > 0)
                // Respect specialization/department strictly
                .filter(c -> (overloaded.getSpecialization() != null
                        && overloaded.getSpecialization().equalsIgnoreCase(c.getSpecialization()))
                        || (overloaded.getDepartmentOrCategory() != null
                        && overloaded.getDepartmentOrCategory().equalsIgnoreCase(c.getDepartmentOrCategory())))
                .filter(c -> c.getWorkloadPct() + 10 < overloaded.getWorkloadPct() || "LOW".equals(c.getWorkloadLevel()))
                .min(Comparator.comparingInt(ProviderCrowdInsightDto::getWorkloadPct)
                        .thenComparingInt(ProviderCrowdInsightDto::getPredictedWaitMinutes))
                .orElse(null);
    }

    private String classifyLevel(double ratio, int count) {
        if (ratio >= 0.70 || count >= 12) return "HIGH";
        if (ratio >= 0.35 || count >= 5) return "MODERATE";
        return "LOW";
    }

    private String classifyWindowCrowd(int occPct, int combinedSignals) {
        if (occPct >= 70 || combinedSignals >= 12) return "High";
        if (occPct >= 35 || combinedSignals >= 5) return "Moderate";
        return "Low";
    }

    private String formatWindowLabel(int startHour, int endHour) {
        return formatHour(startHour) + " – " + formatHour(endHour);
    }

    private String formatHour(int h) {
        if (h == 12) return "12 PM";
        if (h > 12) return (h - 12) + " PM";
        return h + " AM";
    }
}
