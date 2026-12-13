package com.team9.appointment.service;

import com.team9.appointment.dto.branch.BranchResponseDto;
import com.team9.appointment.dto.branch.CreateBranchRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.BranchRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BranchService {

    private final BranchRepository branchRepository;
    private final ProviderRepository providerRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditLogService auditLogService;

    public BranchService(
            BranchRepository branchRepository,
            ProviderRepository providerRepository,
            AppointmentRepository appointmentRepository,
            AuditLogService auditLogService
    ) {
        this.branchRepository = branchRepository;
        this.providerRepository = providerRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<BranchResponseDto> listBranches(String query, boolean activeOnly) {
        LocalDate today = LocalDate.now();
        List<Appointment> todayAppts = appointmentRepository.findAllBySlotDateWithDetails(today);

        return branchRepository.searchBranches(query, activeOnly)
                .stream()
                .map(b -> toDto(b, todayAppts))
                .toList();
    }

    @Transactional(readOnly = true)
    public BranchResponseDto getBranch(Long id) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
        return toDto(branch, appointmentRepository.findAllBySlotDateWithDetails(LocalDate.now()));
    }

    @Transactional
    public BranchResponseDto createBranch(CreateBranchRequest request, CustomUserDetails actor) {
        String code = request.getCode().trim().toUpperCase();
        if (branchRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("A branch with code " + code + " already exists");
        }
        if (request.getClosingTime() != null && request.getOpeningTime() != null
                && !request.getClosingTime().isAfter(request.getOpeningTime())) {
            throw new BadRequestException("Branch closing time must be after opening time");
        }

        Branch b = new Branch();
        b.setName(request.getName().trim());
        b.setCode(code);
        b.setAddress(request.getAddress().trim());
        b.setCity(request.getCity().trim());
        b.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        b.setEmail(request.getEmail() != null ? request.getEmail().trim() : null);
        if (request.getOpeningTime() != null) b.setOpeningTime(request.getOpeningTime());
        if (request.getClosingTime() != null) b.setClosingTime(request.getClosingTime());
        b.setLatitude(request.getLatitude());
        b.setLongitude(request.getLongitude());
        b.setIsActive(request.getIsActive() == null || request.getIsActive());

        Branch saved = branchRepository.save(b);
        if (auditLogService != null) {
            auditLogService.log(actor, "BRANCH_CREATED", "BRANCH", saved.getId(), saved.getCode(),
                    "Created branch " + saved.getName() + " (" + saved.getCity() + ")");
        }
        return toDto(saved, List.of());
    }

    @Transactional
    public BranchResponseDto updateBranch(Long id, CreateBranchRequest request, CustomUserDetails actor) {
        Branch b = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
        if (request.getClosingTime() != null && request.getOpeningTime() != null
                && !request.getClosingTime().isAfter(request.getOpeningTime())) {
            throw new BadRequestException("Branch closing time must be after opening time");
        }

        b.setName(request.getName().trim());
        b.setAddress(request.getAddress().trim());
        b.setCity(request.getCity().trim());
        b.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        b.setEmail(request.getEmail() != null ? request.getEmail().trim() : null);
        if (request.getOpeningTime() != null) b.setOpeningTime(request.getOpeningTime());
        if (request.getClosingTime() != null) b.setClosingTime(request.getClosingTime());
        if (request.getLatitude() != null) b.setLatitude(request.getLatitude());
        if (request.getLongitude() != null) b.setLongitude(request.getLongitude());
        if (request.getIsActive() != null) b.setIsActive(request.getIsActive());

        Branch saved = branchRepository.save(b);
        if (auditLogService != null) {
            auditLogService.log(actor, "BRANCH_UPDATED", "BRANCH", saved.getId(), saved.getCode(),
                    "Updated branch " + saved.getName() + " (active=" + saved.getIsActive() + ")");
        }
        return toDto(saved, appointmentRepository.findAllBySlotDateWithDetails(LocalDate.now()));
    }

    @Transactional
    public void deleteBranch(Long id, CustomUserDetails actor) {
        Branch b = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
        long assignedProviders = providerRepository.countByBranchId(id);
        if (assignedProviders > 0) {
            throw new ConflictException(
                    "Cannot delete branch: " + assignedProviders + " provider(s) are still assigned. Reassign or deactivate instead."
            );
        }
        branchRepository.delete(b);
        if (auditLogService != null) {
            auditLogService.log(actor, "BRANCH_DELETED", "BRANCH", id, b.getCode(),
                    "Deleted branch " + b.getName());
        }
    }

    @Transactional
    public BranchResponseDto assignProviderToBranch(Long branchId, Long providerId, CustomUserDetails actor) {
        Branch b = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
        Provider p = providerRepository.findByIdWithUser(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found"));
        p.setBranch(b);
        p.setClinicOrLocation(b.getName() + " — " + b.getCity());
        providerRepository.save(p);

        if (auditLogService != null) {
            auditLogService.log(actor, "PROVIDER_BRANCH_ASSIGNED", "PROVIDER", p.getId(), b.getCode(),
                    "Assigned " + p.getUser().getFullName() + " to branch " + b.getName());
        }
        return toDto(b, appointmentRepository.findAllBySlotDateWithDetails(LocalDate.now()));
    }

    private BranchResponseDto toDto(Branch b, List<Appointment> todayAppts) {
        long provCount = providerRepository.countByBranchId(b.getId());
        long todayCount = todayAppts.stream()
                .filter(a -> {
                    Branch effective = a.getBranch() != null ? a.getBranch() : a.getProvider().getBranch();
                    return effective != null && effective.getId().equals(b.getId());
                })
                .count();
        long activeQueueCount = todayAppts.stream()
                .filter(a -> QueueService.ACTIVE_QUEUE_STATUSES.contains(a.getStatus()))
                .filter(a -> {
                    Branch effective = a.getBranch() != null ? a.getBranch() : a.getProvider().getBranch();
                    return effective != null && effective.getId().equals(b.getId());
                })
                .count();

        BranchResponseDto dto = new BranchResponseDto();
        dto.setId(b.getId());
        dto.setName(b.getName());
        dto.setCode(b.getCode());
        dto.setAddress(b.getAddress());
        dto.setCity(b.getCity());
        dto.setPhone(b.getPhone());
        dto.setEmail(b.getEmail());
        dto.setOpeningTime(b.getOpeningTime());
        dto.setClosingTime(b.getClosingTime());
        dto.setIsActive(b.getIsActive());
        dto.setLatitude(b.getLatitude());
        dto.setLongitude(b.getLongitude());
        dto.setProviderCount(provCount);
        dto.setTodayAppointmentsCount(todayCount);
        dto.setActiveQueueCount(activeQueueCount);
        dto.setCreatedAt(b.getCreatedAt());
        return dto;
    }
}
