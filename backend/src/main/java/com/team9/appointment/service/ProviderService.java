package com.team9.appointment.service;

import com.team9.appointment.dto.provider.CreateProviderBreakRequest;
import com.team9.appointment.dto.provider.CreateProviderHolidayRequest;
import com.team9.appointment.dto.provider.ProviderBreakDto;
import com.team9.appointment.dto.provider.ProviderHolidayDto;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.dto.provider.ProviderServiceOfferingDto;
import com.team9.appointment.dto.provider.SaveServiceOfferingRequest;
import com.team9.appointment.dto.provider.UpdateProviderProfileRequest;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderBreak;
import com.team9.appointment.entity.ProviderHoliday;
import com.team9.appointment.entity.ProviderServiceOffering;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.BranchRepository;
import com.team9.appointment.repository.ProviderBreakRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.ProviderServiceOfferingRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProviderService {

    private static final String DEFAULT_WORKING_DAYS =
            "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY";

    private final ProviderRepository providerRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final ProviderReviewRepository reviewRepository;
    private final ProviderBreakRepository breakRepository;
    private final ProviderHolidayRepository holidayRepository;
    private final QueueRealtimeService queueRealtimeService;
    private final AuditLogService auditLogService;
    private BranchRepository branchRepository;
    private ProviderServiceOfferingRepository serviceOfferingRepository;

    public ProviderService(
            ProviderRepository providerRepository,
            TimeSlotRepository timeSlotRepository,
            ProviderReviewRepository reviewRepository,
            ProviderBreakRepository breakRepository,
            ProviderHolidayRepository holidayRepository,
            QueueRealtimeService queueRealtimeService,
            AuditLogService auditLogService
    ) {
        this.providerRepository = providerRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.reviewRepository = reviewRepository;
        this.breakRepository = breakRepository;
        this.holidayRepository = holidayRepository;
        this.queueRealtimeService = queueRealtimeService;
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setBranchRepository(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    @Autowired(required = false)
    public void setServiceOfferingRepository(ProviderServiceOfferingRepository serviceOfferingRepository) {
        this.serviceOfferingRepository = serviceOfferingRepository;
    }

    @Transactional(readOnly = true)
    public List<ProviderResponseDto> searchProviders(String query, String department, boolean availableOnly) {
        return providerRepository.searchProviders(query, department, availableOnly)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProviderResponseDto> searchProvidersByBranch(
            String query,
            String department,
            Long branchId,
            boolean availableOnly
    ) {
        if (branchId == null) {
            return searchProviders(query, department, availableOnly);
        }
        return providerRepository.searchProvidersByBranch(query, department, branchId, availableOnly)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> getDepartments() {
        return providerRepository.findDistinctDepartments();
    }

    @Transactional(readOnly = true)
    public ProviderResponseDto getProviderById(Long providerId) {
        Provider provider = providerRepository.findByIdWithUser(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found with id: " + providerId));
        return toDto(provider);
    }

    @Transactional(readOnly = true)
    public ProviderResponseDto getMyProfile(Long userId) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found for current user"));
        return toDto(provider);
    }

    @Transactional
    public ProviderResponseDto updateMyProfile(Long userId, UpdateProviderProfileRequest request) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found for current user"));

        boolean prevAvailable = Boolean.TRUE.equals(provider.getIsAvailable());

        provider.setSpecialization(request.getSpecialization().trim());
        provider.setDepartmentOrCategory(request.getDepartmentOrCategory().trim());
        provider.setClinicOrLocation(
                request.getClinicOrLocation() != null ? request.getClinicOrLocation().trim() : null
        );
        provider.setAvgServiceMinutes(request.getAvgServiceMinutes());
        provider.setBio(request.getBio() != null ? request.getBio().trim() : null);
        provider.setIsAvailable(request.getIsAvailable());

        if (request.getWorkingDays() != null && !request.getWorkingDays().isBlank()) {
            String normalized = Arrays.stream(request.getWorkingDays().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(String::toUpperCase)
                    .collect(Collectors.joining(","));
            if (!normalized.isEmpty()) {
                provider.setWorkingDays(normalized);
            }
        }
        LocalTime start = request.getWorkStartTime() != null ? request.getWorkStartTime() : provider.getWorkStartTime();
        LocalTime end = request.getWorkEndTime() != null ? request.getWorkEndTime() : provider.getWorkEndTime();
        if (start != null && end != null && !end.isAfter(start)) {
            throw new BadRequestException("Working end time must be after start time");
        }
        if (request.getWorkStartTime() != null) {
            provider.setWorkStartTime(request.getWorkStartTime());
        }
        if (request.getWorkEndTime() != null) {
            provider.setWorkEndTime(request.getWorkEndTime());
        }
        if (request.getMaxDailyAppointments() != null) {
            provider.setMaxDailyAppointments(request.getMaxDailyAppointments());
        }
        if (request.getConsultationFee() != null) {
            provider.setConsultationFee(request.getConsultationFee());
        }
        if (request.getBranchId() != null && branchRepository != null) {
            Branch branch = branchRepository.findById(request.getBranchId())
                    .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
            provider.setBranch(branch);
            if (provider.getClinicOrLocation() == null || provider.getClinicOrLocation().isBlank()) {
                provider.setClinicOrLocation(branch.getName() + " - " + branch.getCity());
            }
        }

        Provider saved = providerRepository.save(provider);
        if (prevAvailable != Boolean.TRUE.equals(saved.getIsAvailable())) {
            queueRealtimeService.publishQueueChanged(saved.getId(), LocalDate.now(), "PROVIDER_AVAILABILITY_CHANGED");
        }
        if (auditLogService != null) {
            auditLogService.log(
                    saved.getUser().getId(),
                    saved.getUser().getEmail(),
                    "PROVIDER",
                    "PROVIDER_AVAILABILITY_UPDATED",
                    "PROVIDER",
                    saved.getId(),
                    "PRV-" + saved.getId(),
                    "Updated schedule/profile (isAvailable=" + saved.getIsAvailable() + ", hours="
                            + saved.getWorkStartTime() + "-" + saved.getWorkEndTime() + ")"
            );
        }
        return toDto(saved);
    }

    @Transactional
    public ProviderBreakDto addBreak(Long userId, CreateProviderBreakRequest request) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw new BadRequestException("Break end time must be after break start time");
        }

        ProviderBreak br = new ProviderBreak();
        br.setProvider(provider);
        br.setLabel(request.getLabel().trim());
        br.setStartTime(request.getStartTime());
        br.setEndTime(request.getEndTime());
        ProviderBreak saved = breakRepository.save(br);
        return toBreakDto(saved);
    }

    @Transactional
    public void deleteBreak(Long userId, Long breakId) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        ProviderBreak br = breakRepository.findById(breakId)
                .orElseThrow(() -> new ResourceNotFoundException("Break entry not found"));
        if (!br.getProvider().getId().equals(provider.getId())) {
            throw new AccessDeniedException("You cannot remove another provider's break");
        }
        breakRepository.delete(br);
    }

    @Transactional
    public ProviderHolidayDto addHoliday(Long userId, CreateProviderHolidayRequest request) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        if (request.getHolidayDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("Cannot block a past date as holiday");
        }
        if (holidayRepository.existsByProviderIdAndHolidayDate(provider.getId(), request.getHolidayDate())) {
            throw new ConflictException("Holiday is already marked for " + request.getHolidayDate());
        }

        ProviderHoliday holiday = new ProviderHoliday();
        holiday.setProvider(provider);
        holiday.setHolidayDate(request.getHolidayDate());
        holiday.setReason(
                request.getReason() != null && !request.getReason().isBlank()
                        ? request.getReason().trim()
                        : "Holiday / Leave"
        );
        ProviderHoliday saved = holidayRepository.save(holiday);
        return toHolidayDto(saved);
    }

    @Transactional
    public void deleteHoliday(Long userId, Long holidayId) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        ProviderHoliday holiday = holidayRepository.findById(holidayId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday entry not found"));
        if (!holiday.getProvider().getId().equals(provider.getId())) {
            throw new AccessDeniedException("You cannot remove another provider's holiday");
        }
        holidayRepository.delete(holiday);
    }

    @Transactional(readOnly = true)
    public List<ProviderServiceOfferingDto> getServicesForProvider(Long providerId) {
        if (serviceOfferingRepository == null) {
            return List.of();
        }
        return serviceOfferingRepository.findByProviderIdAndIsActiveTrueOrderByPriceAsc(providerId)
                .stream()
                .map(this::toServiceDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProviderServiceOfferingDto> getMyServices(Long userId) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        if (serviceOfferingRepository == null) {
            return List.of();
        }
        return serviceOfferingRepository.findByProviderIdOrderByIdDesc(provider.getId())
                .stream()
                .map(this::toServiceDto)
                .toList();
    }

    @Transactional
    public ProviderServiceOfferingDto addServiceOffering(Long userId, SaveServiceOfferingRequest request) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        ProviderServiceOffering offering = new ProviderServiceOffering();
        offering.setProvider(provider);
        offering.setName(request.getName().trim());
        offering.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        offering.setDurationMinutes(request.getDurationMinutes());
        offering.setPrice(request.getPrice());
        offering.setIsActive(true);
        return toServiceDto(serviceOfferingRepository.save(offering));
    }

    @Transactional
    public ProviderServiceOfferingDto updateServiceOffering(
            Long userId,
            Long serviceId,
            SaveServiceOfferingRequest request
    ) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        ProviderServiceOffering offering = serviceOfferingRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Service offering not found"));
        if (!offering.getProvider().getId().equals(provider.getId())) {
            throw new AccessDeniedException("You cannot edit another provider's service");
        }
        offering.setName(request.getName().trim());
        offering.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        offering.setDurationMinutes(request.getDurationMinutes());
        offering.setPrice(request.getPrice());
        return toServiceDto(serviceOfferingRepository.save(offering));
    }

    @Transactional
    public void toggleServiceOffering(Long userId, Long serviceId, boolean active) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        ProviderServiceOffering offering = serviceOfferingRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Service offering not found"));
        if (!offering.getProvider().getId().equals(provider.getId())) {
            throw new AccessDeniedException("You cannot modify another provider's service");
        }
        offering.setIsActive(active);
        serviceOfferingRepository.save(offering);
    }

    private ProviderResponseDto toDto(Provider provider) {
        long availableCount = timeSlotRepository.countByProviderIdAndSlotDateGreaterThanEqualAndStatus(
                provider.getId(),
                LocalDate.now(),
                SlotStatus.AVAILABLE
        );

        ProviderResponseDto dto = new ProviderResponseDto();
        dto.setId(provider.getId());
        dto.setUserId(provider.getUser().getId());
        dto.setFullName(provider.getUser().getFullName());
        dto.setEmail(provider.getUser().getEmail());
        dto.setPhone(provider.getUser().getPhone());
        dto.setProfileImageUrl(provider.getUser().getProfileImageUrl());
        dto.setSpecialization(provider.getSpecialization());
        dto.setDepartmentOrCategory(provider.getDepartmentOrCategory());
        dto.setClinicOrLocation(provider.getClinicOrLocation());
        if (provider.getBranch() != null) {
            dto.setBranchId(provider.getBranch().getId());
            dto.setBranchName(provider.getBranch().getName());
            dto.setBranchCity(provider.getBranch().getCity());
            dto.setBranchAddress(provider.getBranch().getAddress());
        }
        dto.setConsultationFee(provider.getConsultationFee());
        dto.setAvgServiceMinutes(provider.getAvgServiceMinutes());
        dto.setBio(provider.getBio());
        dto.setIsAvailable(provider.getIsAvailable());
        dto.setWorkingDays(provider.getWorkingDays() != null ? provider.getWorkingDays() : DEFAULT_WORKING_DAYS);
        dto.setWorkStartTime(provider.getWorkStartTime() != null ? provider.getWorkStartTime() : LocalTime.of(9, 0));
        dto.setWorkEndTime(provider.getWorkEndTime() != null ? provider.getWorkEndTime() : LocalTime.of(18, 0));
        dto.setMaxDailyAppointments(provider.getMaxDailyAppointments() != null ? provider.getMaxDailyAppointments() : 40);
        dto.setBreaks(breakRepository.findByProviderIdOrderByStartTimeAsc(provider.getId())
                .stream()
                .map(this::toBreakDto)
                .toList());
        dto.setHolidays(holidayRepository.findByProviderIdOrderByHolidayDateAsc(provider.getId())
                .stream()
                .map(this::toHolidayDto)
                .toList());
        dto.setAvailableSlotCount(availableCount);
        Double avg = reviewRepository.findAverageRatingByProviderId(provider.getId());
        long reviews = reviewRepository.countByProviderId(provider.getId());
        dto.setAverageRating(avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0);
        dto.setReviewCount(reviews);
        dto.setQueuePaused(provider.getQueuePaused());
        dto.setQueuePauseMessage(provider.getQueuePauseMessage());
        if (serviceOfferingRepository != null) {
            dto.setServices(serviceOfferingRepository.findByProviderIdAndIsActiveTrueOrderByPriceAsc(provider.getId())
                    .stream()
                    .map(this::toServiceDto)
                    .toList());
        } else {
            dto.setServices(List.of());
        }
        return dto;
    }

    private ProviderServiceOfferingDto toServiceDto(ProviderServiceOffering s) {
        ProviderServiceOfferingDto dto = new ProviderServiceOfferingDto();
        dto.setId(s.getId());
        dto.setProviderId(s.getProvider().getId());
        dto.setName(s.getName());
        dto.setDescription(s.getDescription());
        dto.setDurationMinutes(s.getDurationMinutes());
        dto.setPrice(s.getPrice());
        dto.setIsActive(s.getIsActive());
        return dto;
    }

    private ProviderBreakDto toBreakDto(ProviderBreak br) {
        ProviderBreakDto dto = new ProviderBreakDto();
        dto.setId(br.getId());
        dto.setLabel(br.getLabel());
        dto.setStartTime(br.getStartTime());
        dto.setEndTime(br.getEndTime());
        return dto;
    }

    private ProviderHolidayDto toHolidayDto(ProviderHoliday h) {
        ProviderHolidayDto dto = new ProviderHolidayDto();
        dto.setId(h.getId());
        dto.setHolidayDate(h.getHolidayDate());
        dto.setReason(h.getReason());
        return dto;
    }
}
