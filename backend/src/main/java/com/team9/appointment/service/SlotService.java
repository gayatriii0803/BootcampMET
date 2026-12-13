package com.team9.appointment.service;

import com.team9.appointment.dto.slot.CalendarDayDto;
import com.team9.appointment.dto.slot.CreateTimeSlotRequest;
import com.team9.appointment.dto.slot.GenerateScheduleRangeRequest;
import com.team9.appointment.dto.slot.GenerateSlotsRequest;
import com.team9.appointment.dto.slot.ProviderCalendarMonthDto;
import com.team9.appointment.dto.slot.TimeSlotResponseDto;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderBreak;
import com.team9.appointment.entity.ProviderHoliday;
import com.team9.appointment.entity.ProviderLeave;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.ProviderBreakRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SlotService {

    private static final List<AppointmentStatus> ACTIVE_BOOKING_STATUSES = List.of(
            AppointmentStatus.BOOKED,
            AppointmentStatus.CHECKED_IN,
            AppointmentStatus.WAITING,
            AppointmentStatus.SERVING,
            AppointmentStatus.IN_PROGRESS
    );

    private final TimeSlotRepository timeSlotRepository;
    private final ProviderRepository providerRepository;
    private final ProviderBreakRepository breakRepository;
    private final ProviderHolidayRepository holidayRepository;
    private final ProviderLeaveRepository leaveRepository;
    private final AppointmentRepository appointmentRepository;

    public SlotService(
            TimeSlotRepository timeSlotRepository,
            ProviderRepository providerRepository,
            ProviderBreakRepository breakRepository,
            ProviderHolidayRepository holidayRepository,
            ProviderLeaveRepository leaveRepository,
            AppointmentRepository appointmentRepository
    ) {
        this.timeSlotRepository = timeSlotRepository;
        this.providerRepository = providerRepository;
        this.breakRepository = breakRepository;
        this.holidayRepository = holidayRepository;
        this.leaveRepository = leaveRepository;
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional(readOnly = true)
    public TimeSlotResponseDto getSlotById(Long slotId) {
        TimeSlot slot = timeSlotRepository.findByIdWithProvider(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found with id: " + slotId));
        return toDto(slot, slot.getProvider().getUser().getFullName());
    }

    @Transactional(readOnly = true)
    public List<TimeSlotResponseDto> getSlotsByProvider(Long providerId, LocalDate date) {
        Provider provider = providerRepository.findByIdWithUser(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found with id: " + providerId));

        if (date != null && holidayRepository.existsByProviderIdAndHolidayDate(providerId, date)) {
            return List.of();
        }

        List<TimeSlot> slots = (date != null)
                ? timeSlotRepository.findByProviderIdAndSlotDateOrderByStartTimeAsc(providerId, date)
                : timeSlotRepository.findByProviderIdAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
                        providerId,
                        LocalDate.now()
                );

        List<ProviderLeave> activeLeaves = date != null
                ? leaveRepository.findOverlappingLeaves(providerId, date, date)
                : leaveRepository.findByProviderIdAndActiveTrueOrderByStartDateAsc(providerId);

        return slots.stream()
                .filter(s -> !holidayRepository.existsByProviderIdAndHolidayDate(providerId, s.getSlotDate()))
                .filter(s -> activeLeaves.stream().noneMatch(l ->
                        !s.getSlotDate().isBefore(l.getStartDate())
                                && !s.getSlotDate().isAfter(l.getEndDate())
                                && ProviderLeaveService.isTimeCoveredByLeave(l, s)))
                .map(slot -> toDto(slot, provider.getUser().getFullName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TimeSlotResponseDto> getMySlots(Long userId, LocalDate date) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        List<TimeSlot> slots = (date != null)
                ? timeSlotRepository.findByProviderIdAndSlotDateOrderByStartTimeAsc(provider.getId(), date)
                : timeSlotRepository.findByProviderIdAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
                        provider.getId(),
                        LocalDate.now()
                );

        return slots.stream()
                .map(slot -> toDto(slot, provider.getUser().getFullName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProviderCalendarMonthDto getProviderCalendarMonth(Long providerId, Integer year, Integer month) {
        Provider provider = providerRepository.findByIdWithUser(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found with id: " + providerId));

        LocalDate today = LocalDate.now();
        int targetYear = year != null ? year : today.getYear();
        int targetMonth = month != null ? month : today.getMonthValue();
        YearMonth ym = YearMonth.of(targetYear, targetMonth);
        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();

        List<TimeSlot> monthSlots = timeSlotRepository
                .findByProviderIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(providerId, monthStart, monthEnd);
        Map<LocalDate, List<TimeSlot>> slotsByDate = monthSlots.stream()
                .collect(Collectors.groupingBy(TimeSlot::getSlotDate));

        Map<LocalDate, ProviderHoliday> holidaysByDate = holidayRepository
                .findByProviderIdAndHolidayDateBetweenOrderByHolidayDateAsc(providerId, monthStart, monthEnd)
                .stream()
                .collect(Collectors.toMap(ProviderHoliday::getHolidayDate, h -> h, (a, b) -> a));

        List<ProviderLeave> monthLeaves = leaveRepository.findOverlappingLeaves(providerId, monthStart, monthEnd);

        Set<DayOfWeek> workingDaysSet = parseWorkingDays(provider.getWorkingDays());
        int maxDaily = provider.getMaxDailyAppointments() != null ? provider.getMaxDailyAppointments() : 40;

        List<CalendarDayDto> days = new ArrayList<>();
        for (int dayNum = 1; dayNum <= ym.lengthOfMonth(); dayNum++) {
            LocalDate date = ym.atDay(dayNum);
            CalendarDayDto dto = new CalendarDayDto();
            dto.setDate(date);

            boolean isWorkingDay = workingDaysSet.contains(date.getDayOfWeek());
            dto.setWorkingDay(isWorkingDay);

            ProviderHoliday holiday = holidaysByDate.get(date);
            ProviderLeave fullDayLeave = monthLeaves.stream()
                    .filter(l -> !date.isBefore(l.getStartDate()) && !date.isAfter(l.getEndDate()))
                    .filter(l -> l.getStartTime() == null && l.getEndTime() == null)
                    .findFirst()
                    .orElse(null);

            dto.setHoliday(holiday != null || fullDayLeave != null);
            dto.setHolidayReason(
                    holiday != null ? holiday.getReason()
                            : (fullDayLeave != null ? fullDayLeave.getReason() : null)
            );

            List<TimeSlot> daySlots = slotsByDate.getOrDefault(date, List.of());
            int totalSlots = daySlots.size();
            int availableSlots = 0;
            int remainingCap = 0;
            int totalCap = 0;
            int bookedCount = 0;

            for (TimeSlot s : daySlots) {
                totalCap += s.getMaxCapacity();
                bookedCount += s.getBookedCount();
                if (s.getStatus() == SlotStatus.AVAILABLE && s.getBookedCount() < s.getMaxCapacity()) {
                    availableSlots++;
                    remainingCap += (s.getMaxCapacity() - s.getBookedCount());
                }
            }

            dto.setTotalSlots(totalSlots);
            dto.setAvailableSlots(availableSlots);
            dto.setRemainingCapacity(remainingCap);
            dto.setBookedCount(bookedCount);

            if (date.isBefore(today)) {
                dto.setDayState("UNAVAILABLE");
                dto.setStatusReason("Past date");
            } else if (holiday != null) {
                dto.setDayState("UNAVAILABLE");
                dto.setStatusReason("Holiday: " + holiday.getReason());
            } else if (fullDayLeave != null) {
                dto.setDayState("UNAVAILABLE");
                dto.setStatusReason("On Leave: " + fullDayLeave.getReason());
            } else if (!isWorkingDay) {
                dto.setDayState("UNAVAILABLE");
                dto.setStatusReason("Non-working day");
            } else if (!Boolean.TRUE.equals(provider.getIsAvailable())) {
                dto.setDayState("UNAVAILABLE");
                dto.setStatusReason("Provider currently paused");
            } else if (totalSlots == 0) {
                dto.setDayState("UNAVAILABLE");
                dto.setStatusReason("No slots published");
            } else if (availableSlots == 0 || remainingCap == 0) {
                dto.setDayState("FULL");
                dto.setStatusReason("Fully booked");
            } else {
                long activeToday = appointmentRepository.countByProviderAndDateAndStatusIn(
                        providerId, date, ACTIVE_BOOKING_STATUSES
                );
                if (activeToday >= maxDaily) {
                    dto.setDayState("FULL");
                    dto.setStatusReason("Daily capacity limit reached");
                } else if (remainingCap <= Math.max(2, totalCap / 3)) {
                    dto.setDayState("LIMITED");
                    dto.setStatusReason(remainingCap + " slot seat(s) left");
                } else {
                    dto.setDayState("AVAILABLE");
                    dto.setStatusReason(availableSlots + " open slot(s)");
                }
            }

            days.add(dto);
        }

        ProviderCalendarMonthDto result = new ProviderCalendarMonthDto();
        result.setProviderId(provider.getId());
        result.setProviderName(provider.getUser().getFullName());
        result.setYear(targetYear);
        result.setMonth(targetMonth);
        result.setWorkingDays(provider.getWorkingDays());
        result.setWorkStartTime(provider.getWorkStartTime() != null ? provider.getWorkStartTime() : LocalTime.of(9, 0));
        result.setWorkEndTime(provider.getWorkEndTime() != null ? provider.getWorkEndTime() : LocalTime.of(18, 0));
        result.setAvgServiceMinutes(provider.getAvgServiceMinutes());
        result.setMaxDailyAppointments(maxDaily);
        result.setDays(days);
        return result;
    }

    @Transactional
    public TimeSlotResponseDto createSlot(Long userId, CreateTimeSlotRequest request) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        validateDateAndRange(request.getSlotDate(), request.getStartTime(), request.getEndTime());

        if (holidayRepository.existsByProviderIdAndHolidayDate(provider.getId(), request.getSlotDate())) {
            throw new ConflictException("Cannot create slots on a marked holiday (" + request.getSlotDate() + ")");
        }

        List<ProviderBreak> breaks = breakRepository.findByProviderIdOrderByStartTimeAsc(provider.getId());
        if (overlapsBreak(breaks, request.getStartTime(), request.getEndTime())) {
            throw new ConflictException("Slot overlaps with a configured break window");
        }

        if (timeSlotRepository.existsOverlappingSlot(
                provider.getId(),
                request.getSlotDate(),
                request.getStartTime(),
                request.getEndTime()
        )) {
            throw new ConflictException("This time slot overlaps with an existing slot on " + request.getSlotDate());
        }

        TimeSlot slot = new TimeSlot();
        slot.setProvider(provider);
        slot.setSlotDate(request.getSlotDate());
        slot.setStartTime(request.getStartTime());
        slot.setEndTime(request.getEndTime());
        slot.setMaxCapacity(request.getMaxCapacity());
        slot.setBookedCount(0);
        slot.setStatus(SlotStatus.AVAILABLE);

        TimeSlot saved = timeSlotRepository.save(slot);
        return toDto(saved, provider.getUser().getFullName());
    }

    @Transactional
    public List<TimeSlotResponseDto> generateSlots(Long userId, GenerateSlotsRequest request) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        validateDateAndRange(request.getSlotDate(), request.getRangeStartTime(), request.getRangeEndTime());

        if (holidayRepository.existsByProviderIdAndHolidayDate(provider.getId(), request.getSlotDate())) {
            throw new ConflictException("Cannot generate slots on a marked holiday (" + request.getSlotDate() + ")");
        }

        List<ProviderBreak> breaks = breakRepository.findByProviderIdOrderByStartTimeAsc(provider.getId());
        List<TimeSlot> createdSlots = generateSlotsForSingleDate(
                provider,
                request.getSlotDate(),
                request.getRangeStartTime(),
                request.getRangeEndTime(),
                request.getSlotDurationMinutes(),
                request.getMaxCapacity(),
                breaks
        );

        if (createdSlots.isEmpty()) {
            throw new ConflictException("No new slots were generated (check breaks, duration, or overlapping slots)");
        }

        return createdSlots.stream()
                .map(slot -> toDto(slot, provider.getUser().getFullName()))
                .toList();
    }

    @Transactional
    public List<TimeSlotResponseDto> generateScheduleFromSettings(
            Long userId,
            GenerateScheduleRangeRequest request
    ) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        LocalDate today = LocalDate.now();
        if (request.getStartDate().isBefore(today)) {
            throw new BadRequestException("Schedule start date cannot be in the past");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("Schedule end date must be on or after start date");
        }
        if (request.getStartDate().plusDays(31).isBefore(request.getEndDate())) {
            throw new BadRequestException("Schedule auto-generation supports up to 31 days per batch");
        }

        LocalTime startTime = provider.getWorkStartTime() != null ? provider.getWorkStartTime() : LocalTime.of(9, 0);
        LocalTime endTime = provider.getWorkEndTime() != null ? provider.getWorkEndTime() : LocalTime.of(17, 0);
        if (!endTime.isAfter(startTime)) {
            throw new BadRequestException("Configure valid working hours before generating schedule slots");
        }

        int duration = request.getSlotDurationMinutes() != null
                ? request.getSlotDurationMinutes()
                : (provider.getAvgServiceMinutes() != null ? provider.getAvgServiceMinutes() : 30);
        int capacity = request.getMaxCapacity() != null ? request.getMaxCapacity() : 1;

        Set<DayOfWeek> workingDaysSet = parseWorkingDays(provider.getWorkingDays());
        List<ProviderBreak> breaks = breakRepository.findByProviderIdOrderByStartTimeAsc(provider.getId());
        Set<LocalDate> holidays = holidayRepository
                .findByProviderIdAndHolidayDateBetweenOrderByHolidayDateAsc(
                        provider.getId(), request.getStartDate(), request.getEndDate()
                )
                .stream()
                .map(ProviderHoliday::getHolidayDate)
                .collect(Collectors.toSet());

        List<TimeSlot> allCreated = new ArrayList<>();
        LocalDate cursor = request.getStartDate();
        while (!cursor.isAfter(request.getEndDate())) {
            if (workingDaysSet.contains(cursor.getDayOfWeek()) && !holidays.contains(cursor)) {
                allCreated.addAll(generateSlotsForSingleDate(
                        provider, cursor, startTime, endTime, duration, capacity, breaks
                ));
            }
            cursor = cursor.plusDays(1);
        }

        if (allCreated.isEmpty()) {
            throw new ConflictException(
                    "No slots were generated (dates may be holidays, non-working days, or already have slots)"
            );
        }

        return allCreated.stream()
                .map(slot -> toDto(slot, provider.getUser().getFullName()))
                .toList();
    }

    private List<TimeSlot> generateSlotsForSingleDate(
            Provider provider,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            int duration,
            int maxCapacity,
            List<ProviderBreak> breaks
    ) {
        List<TimeSlot> createdSlots = new ArrayList<>();
        LocalTime cursor = startTime;

        while (!cursor.plusMinutes(duration).isAfter(endTime)) {
            LocalTime slotEnd = cursor.plusMinutes(duration);

            if (!overlapsBreak(breaks, cursor, slotEnd)
                    && !timeSlotRepository.existsOverlappingSlot(provider.getId(), date, cursor, slotEnd)) {
                TimeSlot slot = new TimeSlot();
                slot.setProvider(provider);
                slot.setSlotDate(date);
                slot.setStartTime(cursor);
                slot.setEndTime(slotEnd);
                slot.setMaxCapacity(maxCapacity);
                slot.setBookedCount(0);
                slot.setStatus(SlotStatus.AVAILABLE);
                createdSlots.add(timeSlotRepository.save(slot));
            }
            cursor = slotEnd;
        }
        return createdSlots;
    }

    private boolean overlapsBreak(List<ProviderBreak> breaks, LocalTime start, LocalTime end) {
        if (breaks == null || breaks.isEmpty()) {
            return false;
        }
        return breaks.stream()
                .anyMatch(br -> start.isBefore(br.getEndTime()) && end.isAfter(br.getStartTime()));
    }

    private Set<DayOfWeek> parseWorkingDays(String workingDays) {
        if (workingDays == null || workingDays.isBlank()) {
            return Set.of(DayOfWeek.values());
        }
        Set<DayOfWeek> parsed = Arrays.stream(workingDays.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return DayOfWeek.valueOf(s.toUpperCase());
                    } catch (IllegalArgumentException ex) {
                        return null;
                    }
                })
                .filter(d -> d != null)
                .collect(Collectors.toSet());
        return parsed.isEmpty() ? Set.of(DayOfWeek.values()) : parsed;
    }

    @Transactional
    public TimeSlotResponseDto updateSlotStatus(Long slotId, SlotStatus requestedStatus, CustomUserDetails actor) {
        TimeSlot slot = timeSlotRepository.findByIdWithProvider(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found with id: " + slotId));

        verifySlotOwnershipOrAdmin(slot, actor);

        if (requestedStatus == SlotStatus.AVAILABLE && slot.getBookedCount() >= slot.getMaxCapacity()) {
            slot.setStatus(SlotStatus.FULL);
        } else {
            slot.setStatus(requestedStatus);
        }

        TimeSlot saved = timeSlotRepository.save(slot);
        return toDto(saved, slot.getProvider().getUser().getFullName());
    }

    @Transactional
    public void deleteSlot(Long slotId, CustomUserDetails actor) {
        TimeSlot slot = timeSlotRepository.findByIdWithProvider(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found with id: " + slotId));

        verifySlotOwnershipOrAdmin(slot, actor);

        if (slot.getBookedCount() > 0) {
            throw new ConflictException("Cannot delete a slot that already has booked appointments. Block it instead.");
        }

        timeSlotRepository.delete(slot);
    }

    private void verifySlotOwnershipOrAdmin(TimeSlot slot, CustomUserDetails actor) {
        boolean isAdmin = actor.getRole() == Role.ADMIN;
        boolean isOwner = slot.getProvider().getUser().getId().equals(actor.getId());
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("You do not own this time slot");
        }
    }

    private void validateDateAndRange(LocalDate date, LocalTime start, LocalTime end) {
        if (date.isBefore(LocalDate.now())) {
            throw new BadRequestException("Cannot create slots for a past date");
        }
        if (!end.isAfter(start)) {
            throw new BadRequestException("End time must be after start time");
        }
    }

    public TimeSlotResponseDto toDto(TimeSlot slot, String providerName) {
        TimeSlotResponseDto dto = new TimeSlotResponseDto();
        dto.setId(slot.getId());
        dto.setProviderId(slot.getProvider().getId());
        dto.setProviderName(providerName);
        dto.setSlotDate(slot.getSlotDate());
        dto.setStartTime(slot.getStartTime());
        dto.setEndTime(slot.getEndTime());
        dto.setMaxCapacity(slot.getMaxCapacity());
        dto.setBookedCount(slot.getBookedCount());
        dto.setRemainingCapacity(Math.max(0, slot.getMaxCapacity() - slot.getBookedCount()));
        dto.setStatus(slot.getStatus());
        return dto;
    }
}
