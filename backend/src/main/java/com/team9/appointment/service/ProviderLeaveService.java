package com.team9.appointment.service;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.provider.CreateProviderLeaveRequest;
import com.team9.appointment.dto.provider.LeaveAlternativesDto;
import com.team9.appointment.dto.provider.ProviderLeaveResponseDto;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.dto.slot.TimeSlotResponseDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderLeave;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.LeaveType;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProviderLeaveService {

    private static final List<AppointmentStatus> AFFECTED_STATUSES = List.of(
            AppointmentStatus.BOOKED,
            AppointmentStatus.CHECKED_IN,
            AppointmentStatus.WAITING
    );

    private final ProviderLeaveRepository leaveRepository;
    private final ProviderRepository providerRepository;
    private final AppointmentRepository appointmentRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final AppointmentService appointmentService;
    private final ProviderService providerService;
    private final SlotService slotService;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;
    private final QueueRealtimeService queueRealtimeService;
    private final AuditLogService auditLogService;

    public ProviderLeaveService(
            ProviderLeaveRepository leaveRepository,
            ProviderRepository providerRepository,
            AppointmentRepository appointmentRepository,
            TimeSlotRepository timeSlotRepository,
            AppointmentService appointmentService,
            ProviderService providerService,
            SlotService slotService,
            NotificationService notificationService,
            ApplicationEventPublisher eventPublisher,
            QueueRealtimeService queueRealtimeService,
            AuditLogService auditLogService
    ) {
        this.leaveRepository = leaveRepository;
        this.providerRepository = providerRepository;
        this.appointmentRepository = appointmentRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.appointmentService = appointmentService;
        this.providerService = providerService;
        this.slotService = slotService;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
        this.queueRealtimeService = queueRealtimeService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ProviderLeaveResponseDto applyLeave(Long userId, CreateProviderLeaveRequest request, CustomUserDetails actor) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        if (request.getStartDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("Leave start date cannot be in the past");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("Leave end date must be on or after start date");
        }
        if ((request.getStartTime() != null) != (request.getEndTime() != null)) {
            throw new BadRequestException("Provide both start and end time for partial-day leave, or leave both empty for full-day");
        }
        if (request.getStartTime() != null && !request.getEndTime().isAfter(request.getStartTime())) {
            throw new BadRequestException("Leave end time must be after start time");
        }

        ProviderLeave leave = new ProviderLeave();
        leave.setProvider(provider);
        leave.setLeaveType(request.getLeaveType() != null ? request.getLeaveType() : LeaveType.PLANNED_LEAVE);
        leave.setStartDate(request.getStartDate());
        leave.setEndDate(request.getEndDate());
        leave.setStartTime(request.getStartTime());
        leave.setEndTime(request.getEndTime());
        leave.setReason(
                request.getReason() != null && !request.getReason().isBlank()
                        ? request.getReason().trim()
                        : (leave.getLeaveType() == LeaveType.EMERGENCY ? "Emergency Unavailability" : "Planned Leave")
        );
        leave.setActive(true);
        ProviderLeave saved = leaveRepository.save(leave);

        List<Appointment> affected = findAffectedAppointments(provider.getId(), saved);
        for (Appointment appt : affected) {
            notificationService.sendNotification(
                    appt.getCustomer(),
                    "Provider Unavailable — Action Required (" + appt.getBookingReference() + ")",
                    provider.getUser().getFullName() + " declared "
                            + (saved.getLeaveType() == LeaveType.EMERGENCY ? "emergency unavailability" : "leave")
                            + " on " + appt.getTimeSlot().getSlotDate() + " (" + saved.getReason() + "). "
                            + "Your appointment was NOT cancelled automatically—please check My Appointments to reschedule or view alternative providers.",
                    NotificationType.LEAVE_ALERT,
                    appt.getId()
            );

            eventPublisher.publishEvent(new AppointmentSmsEvent(
                    AppointmentSmsEvent.EventType.PROVIDER_LEAVE,
                    appt.getId(),
                    appt.getBookingReference(),
                    appt.getCustomer().getFullName(),
                    appt.getCustomer().getPhone(),
                    provider.getUser().getFullName(),
                    appt.getTimeSlot().getSlotDate(),
                    appt.getTimeSlot().getStartTime(),
                    appt.getCustomer().getEmail(),
                    appt.getTokenNumber()
            ));
        }

        auditLogService.log(
                actor,
                "PROVIDER_LEAVE_CREATED",
                "PROVIDER_LEAVE",
                saved.getId(),
                "LV-" + saved.getId(),
                saved.getLeaveType().name() + " from " + saved.getStartDate() + " to " + saved.getEndDate()
                        + " (" + affected.size() + " affected appointments notified)"
        );

        queueRealtimeService.publishQueueChanged(provider.getId(), saved.getStartDate(), "PROVIDER_LEAVE");
        return toDto(saved, affected);
    }

    @Transactional(readOnly = true)
    public List<ProviderLeaveResponseDto> getMyLeaves(Long userId) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        return leaveRepository.findByProviderIdAndActiveTrueOrderByStartDateAsc(provider.getId())
                .stream()
                .map(leave -> toDto(leave, findAffectedAppointments(provider.getId(), leave)))
                .toList();
    }

    @Transactional
    public void cancelLeave(Long userId, Long leaveId, CustomUserDetails actor) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        ProviderLeave leave = leaveRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave record not found"));
        if (!leave.getProvider().getId().equals(provider.getId())) {
            throw new AccessDeniedException("You cannot modify another provider's leave record");
        }
        leave.setActive(false);
        leaveRepository.save(leave);

        auditLogService.log(
                actor,
                "PROVIDER_LEAVE_CANCELLED",
                "PROVIDER_LEAVE",
                leave.getId(),
                "LV-" + leave.getId(),
                "Re-opened schedule for " + leave.getStartDate() + " to " + leave.getEndDate()
        );
        queueRealtimeService.publishQueueChanged(provider.getId(), leave.getStartDate(), "PROVIDER_LEAVE_CANCELLED");
    }

    @Transactional(readOnly = true)
    public LeaveAlternativesDto getAlternativesForAppointment(Long appointmentId, Long customerId) {
        Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        if (!appt.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You can only check alternatives for your own appointment");
        }

        Provider currentProv = appt.getProvider();
        LocalDate slotDate = appt.getTimeSlot().getSlotDate();
        List<ProviderLeave> leaves = leaveRepository.findOverlappingLeaves(currentProv.getId(), slotDate, slotDate);
        ProviderLeave matchingLeave = leaves.stream()
                .filter(l -> isTimeCoveredByLeave(l, appt.getTimeSlot()))
                .findFirst()
                .orElse(null);

        List<ProviderResponseDto> altProviders = providerService
                .searchProviders(null, currentProv.getDepartmentOrCategory(), true)
                .stream()
                .filter(p -> !p.getId().equals(currentProv.getId()))
                .limit(5)
                .toList();

        List<TimeSlotResponseDto> altSlots = slotService.getSlotsByProvider(currentProv.getId(), null)
                .stream()
                .filter(s -> s.getStatus() == SlotStatus.AVAILABLE && !s.getId().equals(appt.getTimeSlot().getId()))
                .filter(s -> leaveRepository.findOverlappingLeaves(currentProv.getId(), s.getSlotDate(), s.getSlotDate()).isEmpty())
                .limit(10)
                .toList();

        LeaveAlternativesDto dto = new LeaveAlternativesDto();
        dto.setAppointmentId(appt.getId());
        dto.setBookingReference(appt.getBookingReference());
        dto.setCurrentProviderName(currentProv.getUser().getFullName());
        dto.setAffectedByLeave(matchingLeave != null);
        dto.setLeaveReason(matchingLeave != null ? matchingLeave.getReason() : null);
        dto.setAlternativeProviders(altProviders);
        dto.setAlternativeSlots(altSlots);
        return dto;
    }

    private List<Appointment> findAffectedAppointments(Long providerId, ProviderLeave leave) {
        return appointmentRepository
                .findByProviderAndDateBetweenWithDetails(providerId, leave.getStartDate(), leave.getEndDate())
                .stream()
                .filter(a -> AFFECTED_STATUSES.contains(a.getStatus()))
                .filter(a -> isTimeCoveredByLeave(leave, a.getTimeSlot()))
                .toList();
    }

    public static boolean isTimeCoveredByLeave(ProviderLeave leave, TimeSlot slot) {
        if (leave.getStartTime() == null || leave.getEndTime() == null) {
            return true;
        }
        return slot.getStartTime().isBefore(leave.getEndTime())
                && slot.getEndTime().isAfter(leave.getStartTime());
    }

    private ProviderLeaveResponseDto toDto(ProviderLeave leave, List<Appointment> affected) {
        ProviderLeaveResponseDto dto = new ProviderLeaveResponseDto();
        dto.setId(leave.getId());
        dto.setProviderId(leave.getProvider().getId());
        dto.setLeaveType(leave.getLeaveType());
        dto.setStartDate(leave.getStartDate());
        dto.setEndDate(leave.getEndDate());
        dto.setStartTime(leave.getStartTime());
        dto.setEndTime(leave.getEndTime());
        dto.setReason(leave.getReason());
        dto.setActive(leave.getActive());
        dto.setCreatedAt(leave.getCreatedAt());
        List<AppointmentResponseDto> affectedDtos = affected.stream()
                .map(appointmentService::toDto)
                .toList();
        dto.setAffectedAppointmentsCount(affectedDtos.size());
        dto.setAffectedAppointments(affectedDtos);
        return dto;
    }
}
