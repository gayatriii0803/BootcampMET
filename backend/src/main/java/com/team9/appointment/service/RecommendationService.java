package com.team9.appointment.service;

import com.team9.appointment.dto.slot.SlotRecommendationDto;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderHoliday;
import com.team9.appointment.entity.ProviderLeave;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rule-based smart appointment recommender using real provider schedules,
 * slot occupancy, crowd levels, ratings, and alternative provider fallback.
 */
@Service
public class RecommendationService {

    private final ProviderRepository providerRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final ProviderHolidayRepository holidayRepository;
    private final ProviderLeaveRepository leaveRepository;
    private final ProviderReviewRepository reviewRepository;

    public RecommendationService(
            ProviderRepository providerRepository,
            TimeSlotRepository timeSlotRepository,
            ProviderHolidayRepository holidayRepository,
            ProviderLeaveRepository leaveRepository,
            ProviderReviewRepository reviewRepository
    ) {
        this.providerRepository = providerRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.holidayRepository = holidayRepository;
        this.leaveRepository = leaveRepository;
        this.reviewRepository = reviewRepository;
    }

    @Transactional(readOnly = true)
    public List<SlotRecommendationDto> getRecommendations(
            LocalDate preferredDate,
            LocalTime preferredTime,
            String department,
            Long preferredProviderId,
            int limit
    ) {
        return getRecommendations(preferredDate, preferredTime, department, preferredProviderId, null, limit);
    }

    @Transactional(readOnly = true)
    public List<SlotRecommendationDto> getRecommendations(
            LocalDate preferredDate,
            LocalTime preferredTime,
            String department,
            Long preferredProviderId,
            Long branchId,
            int limit
    ) {
        LocalDate today = LocalDate.now();
        LocalTime nowTime = LocalTime.now();
        LocalDate targetDate = (preferredDate != null && !preferredDate.isBefore(today)) ? preferredDate : today;
        LocalDate horizonEnd = targetDate.plusDays(14);

        Provider requestedProvider = preferredProviderId != null
                ? providerRepository.findByIdWithUser(preferredProviderId).orElse(null)
                : null;
        String effectiveDepartment = (department != null && !department.isBlank())
                ? department.trim()
                : (requestedProvider != null ? requestedProvider.getDepartmentOrCategory() : null);

        List<Provider> candidates = branchId != null
                ? providerRepository.searchProvidersByBranch(null, effectiveDepartment, branchId, true)
                : providerRepository.searchProviders(null, effectiveDepartment, true);
        if (candidates.isEmpty() && requestedProvider != null) {
            candidates = branchId != null
                    ? providerRepository.searchProvidersByBranch(null, null, branchId, true)
                    : providerRepository.searchProviders(null, null, true);
        }

        List<SlotRecommendationDto> scored = new ArrayList<>();
        boolean requestedHasPreferredDateSlots = false;

        if (requestedProvider != null && Boolean.TRUE.equals(requestedProvider.getIsAvailable())) {
            requestedHasPreferredDateSlots = !loadValidSlots(requestedProvider, targetDate, targetDate, nowTime).isEmpty();
        }

        SlotRecommendationDto earliestDto = null;

        for (Provider provider : candidates) {
            List<TimeSlot> validSlots = loadValidSlots(provider, today, horizonEnd, nowTime);
            if (validSlots.isEmpty()) continue;

            Double rawAvg = reviewRepository.findAverageRatingByProviderId(provider.getId());
            long reviewCount = reviewRepository.countByProviderId(provider.getId());
            double avgRating = rawAvg != null ? Math.round(rawAvg * 10.0) / 10.0 : 0.0;
            int avgMins = provider.getAvgServiceMinutes() != null ? provider.getAvgServiceMinutes() : 15;

            Map<LocalDate, List<TimeSlot>> byDate = timeSlotRepository
                    .findByProviderIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(provider.getId(), today, horizonEnd)
                    .stream()
                    .collect(Collectors.groupingBy(TimeSlot::getSlotDate));

            for (TimeSlot slot : validSlots) {
                int remaining = Math.max(0, slot.getMaxCapacity() - slot.getBookedCount());
                List<TimeSlot> daySlots = byDate.getOrDefault(slot.getSlotDate(), List.of());
                int totalCap = daySlots.stream().mapToInt(TimeSlot::getMaxCapacity).sum();
                int totalBooked = daySlots.stream().mapToInt(TimeSlot::getBookedCount).sum();
                double dayOccupancy = totalCap > 0 ? (double) totalBooked / totalCap : 0.0;

                int score = 0;
                List<String> tags = new ArrayList<>();
                List<String> reasons = new ArrayList<>();

                // 1. Date match / proximity
                long dayDiff = Math.abs(java.time.temporal.ChronoUnit.DAYS.between(targetDate, slot.getSlotDate()));
                if (dayDiff == 0) {
                    score += 35;
                    reasons.add("Matches target date (" + slot.getSlotDate() + ")");
                } else {
                    int proxPts = Math.max(0, 30 - (int) (dayDiff * 3));
                    score += proxPts;
                }

                // 2. Time preference match
                if (preferredTime != null) {
                    long minsDiff = Math.abs(Duration.between(preferredTime, slot.getStartTime()).toMinutes());
                    if (minsDiff <= 30) {
                        score += 25;
                        tags.add("Ideal Time");
                        reasons.add("Near preferred " + preferredTime.toString().substring(0, 5));
                    } else if (minsDiff <= 90) {
                        score += 15;
                        reasons.add("Close to preferred time");
                    }
                }

                // 3. Less crowded / occupancy score
                String crowdLevel;
                if (dayOccupancy < 0.35 && remaining >= 1) {
                    score += 20;
                    crowdLevel = "LOW_TRAFFIC";
                    tags.add("Less Busy");
                    reasons.add("Low daily crowd (" + Math.round(dayOccupancy * 100) + "% booked)");
                } else if (dayOccupancy < 0.7) {
                    score += 10;
                    crowdLevel = "MODERATE";
                    reasons.add("Balanced schedule load");
                } else {
                    crowdLevel = "BUSY";
                }

                // 4. Provider quality & duration
                if (avgRating >= 4.0) {
                    score += (int) Math.round(avgRating * 4);
                    tags.add("Top Rated " + avgRating + "★");
                    reasons.add(avgRating + "★ rating (" + reviewCount + " reviews)");
                } else {
                    score += 6;
                }
                if (avgMins <= 20) {
                    score += 8;
                    reasons.add("Fast ~" + avgMins + "m consultations");
                }

                // 5. Preferred provider match vs Alternative suggestion
                boolean isAlternative = false;
                if (preferredProviderId != null) {
                    if (provider.getId().equals(preferredProviderId)) {
                        score += 22;
                        tags.add("Preferred Provider");
                    } else if (!requestedHasPreferredDateSlots) {
                        isAlternative = true;
                        score += 12;
                        tags.add("Alternative Specialist");
                        reasons.add("Suggested because preferred provider has no slots on " + targetDate);
                    }
                }

                if (tags.isEmpty()) {
                    tags.add("Available");
                }

                SlotRecommendationDto dto = new SlotRecommendationDto();
                dto.setSlotId(slot.getId());
                dto.setProviderId(provider.getId());
                dto.setProviderName(provider.getUser().getFullName());
                dto.setSpecialization(provider.getSpecialization());
                dto.setDepartmentOrCategory(provider.getDepartmentOrCategory());
                dto.setClinicOrLocation(provider.getClinicOrLocation());
                if (provider.getBranch() != null) {
                    dto.setBranchId(provider.getBranch().getId());
                    dto.setBranchName(provider.getBranch().getName());
                }
                dto.setSlotDate(slot.getSlotDate());
                dto.setStartTime(slot.getStartTime());
                dto.setEndTime(slot.getEndTime());
                dto.setRemainingCapacity(remaining);
                dto.setAvgServiceMinutes(avgMins);
                dto.setAverageRating(avgRating);
                dto.setReviewCount(reviewCount);
                dto.setCrowdLevel(crowdLevel);
                dto.setScore(score);
                dto.setTags(tags);
                dto.setAlternativeProvider(isAlternative);
                dto.setExplanation(String.join(" • ", reasons));

                scored.add(dto);

                if (earliestDto == null
                        || dto.getSlotDate().isBefore(earliestDto.getSlotDate())
                        || (dto.getSlotDate().equals(earliestDto.getSlotDate())
                                && dto.getStartTime().isBefore(earliestDto.getStartTime()))) {
                    earliestDto = dto;
                }
            }
        }

        if (earliestDto != null) {
            List<String> tags = new ArrayList<>(earliestDto.getTags());
            if (!tags.contains("Earliest Available")) {
                tags.add(0, "Earliest Available");
            }
            earliestDto.setTags(tags);
            earliestDto.setScore(earliestDto.getScore() + 10);
            earliestDto.setExplanation("Earliest open appointment • " + earliestDto.getExplanation());
        }

        // Keep top recommendations across varied providers/times
        int safeLimit = Math.max(1, Math.min(limit, 15));
        return scored.stream()
                .sorted(Comparator.comparingInt(SlotRecommendationDto::getScore).reversed()
                        .thenComparing(SlotRecommendationDto::getSlotDate)
                        .thenComparing(SlotRecommendationDto::getStartTime))
                .limit(safeLimit)
                .toList();
    }

    private List<TimeSlot> loadValidSlots(Provider provider, LocalDate fromDate, LocalDate toDate, LocalTime nowTime) {
        LocalDate today = LocalDate.now();
        List<TimeSlot> raw = timeSlotRepository
                .findByProviderIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(provider.getId(), fromDate, toDate);
        if (raw.isEmpty()) return List.of();

        Set<DayOfWeek> workingDays = parseWorkingDays(provider.getWorkingDays());
        Set<LocalDate> holidays = holidayRepository.findByProviderIdOrderByHolidayDateAsc(provider.getId())
                .stream()
                .map(ProviderHoliday::getHolidayDate)
                .collect(Collectors.toSet());
        List<ProviderLeave> leaves = leaveRepository.findOverlappingLeaves(provider.getId(), fromDate, toDate);

        return raw.stream()
                .filter(s -> s.getStatus() == SlotStatus.AVAILABLE && s.getBookedCount() < s.getMaxCapacity())
                .filter(s -> !s.getSlotDate().isBefore(today))
                .filter(s -> !s.getSlotDate().equals(today) || s.getEndTime().isAfter(nowTime))
                .filter(s -> workingDays.contains(s.getSlotDate().getDayOfWeek()))
                .filter(s -> !holidays.contains(s.getSlotDate()))
                .filter(s -> leaves.stream().noneMatch(l ->
                        !s.getSlotDate().isBefore(l.getStartDate())
                                && !s.getSlotDate().isAfter(l.getEndDate())
                                && ProviderLeaveService.isTimeCoveredByLeave(l, s)))
                .toList();
    }

    private Set<DayOfWeek> parseWorkingDays(String workingDaysCsv) {
        if (workingDaysCsv == null || workingDaysCsv.isBlank()) {
            return Arrays.stream(DayOfWeek.values()).collect(Collectors.toSet());
        }
        Set<DayOfWeek> days = new HashSet<>();
        for (String token : workingDaysCsv.split(",")) {
            try {
                days.add(DayOfWeek.valueOf(token.trim().toUpperCase()));
            } catch (IllegalArgumentException ignored) {
                // Skip invalid entry
            }
        }
        return days.isEmpty() ? Arrays.stream(DayOfWeek.values()).collect(Collectors.toSet()) : days;
    }
}
