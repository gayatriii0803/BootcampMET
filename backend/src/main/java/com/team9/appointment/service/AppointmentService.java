package com.team9.appointment.service;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.appointment.CreateAppointmentRequest;
import com.team9.appointment.dto.appointment.CreateRecurringAppointmentRequest;
import com.team9.appointment.dto.appointment.RecurringBookingResultDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.DependentProfile;
import com.team9.appointment.entity.PlatformPolicy;
import com.team9.appointment.entity.PromoCoupon;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderBreak;
import com.team9.appointment.entity.ProviderLeave;
import com.team9.appointment.entity.ProviderServiceOffering;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.entity.enums.PaymentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.entity.enums.VisitMode;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.DependentProfileRepository;
import com.team9.appointment.repository.PlatformPolicyRepository;
import com.team9.appointment.repository.PromoCouponRepository;
import com.team9.appointment.repository.ProviderBreakRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.ProviderServiceOfferingRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppointmentService {

    private static final List<AppointmentStatus> ACTIVE_STATUSES = List.of(
            AppointmentStatus.BOOKED,
            AppointmentStatus.CHECKED_IN,
            AppointmentStatus.WAITING,
            AppointmentStatus.SERVING,
            AppointmentStatus.IN_PROGRESS
    );

    private static final String REF_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppointmentRepository appointmentRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final UserRepository userRepository;
    private final ProviderRepository providerRepository;
    private final NotificationService notificationService;
    private final WaitlistService waitlistService;
    private final ApplicationEventPublisher eventPublisher;
    private final ProviderReviewRepository reviewRepository;
    private final ProviderHolidayRepository holidayRepository;
    private final ProviderBreakRepository breakRepository;
    private final ProviderLeaveRepository leaveRepository;
    private final QueueRealtimeService queueRealtimeService;
    private final AuditLogService auditLogService;
    private NoShowService noShowService;
    private ProviderServiceOfferingRepository serviceOfferingRepository;
    private PromoCouponRepository promoCouponRepository;
    private PlatformPolicyRepository policyRepository;
    private DependentProfileRepository dependentProfileRepository;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            TimeSlotRepository timeSlotRepository,
            UserRepository userRepository,
            ProviderRepository providerRepository,
            NotificationService notificationService,
            WaitlistService waitlistService,
            ApplicationEventPublisher eventPublisher,
            ProviderReviewRepository reviewRepository,
            ProviderHolidayRepository holidayRepository,
            ProviderBreakRepository breakRepository,
            ProviderLeaveRepository leaveRepository,
            QueueRealtimeService queueRealtimeService,
            AuditLogService auditLogService
    ) {
        this.appointmentRepository = appointmentRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.notificationService = notificationService;
        this.waitlistService = waitlistService;
        this.eventPublisher = eventPublisher;
        this.reviewRepository = reviewRepository;
        this.holidayRepository = holidayRepository;
        this.breakRepository = breakRepository;
        this.leaveRepository = leaveRepository;
        this.queueRealtimeService = queueRealtimeService;
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setNoShowService(NoShowService noShowService) {
        this.noShowService = noShowService;
    }

    @Autowired(required = false)
    public void setProductionHelpers(
            ProviderServiceOfferingRepository serviceOfferingRepository,
            PromoCouponRepository promoCouponRepository,
            PlatformPolicyRepository policyRepository
    ) {
        this.serviceOfferingRepository = serviceOfferingRepository;
        this.promoCouponRepository = promoCouponRepository;
        this.policyRepository = policyRepository;
    }

    @Autowired(required = false)
    public void setDependentProfileRepository(DependentProfileRepository dependentProfileRepository) {
        this.dependentProfileRepository = dependentProfileRepository;
    }

    @Transactional
    public AppointmentResponseDto bookAppointment(Long customerId, CreateAppointmentRequest request) {
        // Acquire pessimistic write lock on the slot row to prevent simultaneous double-booking
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(request.getTimeSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found with id: " + request.getTimeSlotId()));

        Provider provider = slot.getProvider();
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));

        if (noShowService != null) {
            noShowService.validateBookingAllowed(customer);
        }

        if (!Boolean.TRUE.equals(provider.getIsAvailable())) {
            throw new ConflictException("This provider is currently not accepting appointments");
        }
        if (provider.getUser().getId().equals(customerId)) {
            throw new BadRequestException("You cannot book your own provider slot");
        }
        if (slot.getStatus() == SlotStatus.BLOCKED) {
            throw new ConflictException("This time slot is blocked by the provider");
        }
        if (slot.getStatus() == SlotStatus.FULL || slot.getBookedCount() >= slot.getMaxCapacity()) {
            throw new ConflictException("This time slot is already full");
        }

        LocalDate today = LocalDate.now();
        if (slot.getSlotDate().isBefore(today)
                || (slot.getSlotDate().equals(today) && slot.getEndTime().isBefore(LocalTime.now()))) {
            throw new BadRequestException("Cannot book a time slot that has already passed");
        }

        validateProviderScheduleRules(provider, slot);

        if (appointmentRepository.existsByCustomerIdAndTimeSlotIdAndStatusIn(
                customerId, slot.getId(), ACTIVE_STATUSES)) {
            throw new ConflictException("You have already booked this time slot");
        }

        if (appointmentRepository.existsCustomerTimeOverlap(
                customerId, slot.getSlotDate(), slot.getStartTime(), slot.getEndTime(), ACTIVE_STATUSES)) {
            throw new ConflictException("You already have another active appointment overlapping this time window");
        }

        int nextBooked = slot.getBookedCount() + 1;
        slot.setBookedCount(nextBooked);
        if (nextBooked >= slot.getMaxCapacity()) {
            slot.setStatus(SlotStatus.FULL);
        }
        timeSlotRepository.save(slot);

        int maxToken = appointmentRepository.findMaxTokenNumberForProviderAndDate(provider.getId(), slot.getSlotDate());

        Appointment appointment = new Appointment();
        appointment.setBookingReference(generateUniqueReference(slot.getSlotDate()));
        appointment.setQrToken(generateUniqueQrToken());
        appointment.setCustomer(customer);
        appointment.setProvider(provider);
        appointment.setTimeSlot(slot);
        appointment.setBranch(provider.getBranch());
        appointment.setTokenNumber(maxToken + 1);
        appointment.setStatus(AppointmentStatus.BOOKED);
        appointment.setReason(request.getReason() != null ? request.getReason().trim() : null);

        VisitMode requestedMode = request.getVisitMode() != null ? request.getVisitMode() : VisitMode.IN_PERSON;
        appointment.setVisitMode(requestedMode);
        if (requestedMode == VisitMode.VIRTUAL) {
            appointment.setMeetingUrl(buildVirtualMeetingUrl(appointment.getBookingReference()));
        }

        if (request.getDependentProfileId() != null) {
            if (dependentProfileRepository == null) {
                throw new BadRequestException("Dependent booking is not configured");
            }
            DependentProfile dependent = dependentProfileRepository
                    .findByIdAndUserId(request.getDependentProfileId(), customerId)
                    .orElseThrow(() -> new BadRequestException("Selected family/dependent profile does not belong to your account"));
            appointment.setDependentProfileId(dependent.getId());
            appointment.setPatientName(dependent.getFullName());
            appointment.setPatientRelationship(dependent.getRelationship());
        }

        BigDecimal baseFee = provider.getConsultationFee() != null
                ? provider.getConsultationFee()
                : new BigDecimal("500.00");
        if (request.getServiceOfferingId() != null) {
            if (serviceOfferingRepository == null) {
                throw new BadRequestException("Service offerings are not enabled");
            }
            ProviderServiceOffering offering = serviceOfferingRepository.findById(request.getServiceOfferingId())
                    .orElseThrow(() -> new ResourceNotFoundException("Selected service not found"));
            if (!offering.getProvider().getId().equals(provider.getId()) || !Boolean.TRUE.equals(offering.getIsActive())) {
                throw new BadRequestException("Selected service does not belong to this provider");
            }
            appointment.setServiceOfferingId(offering.getId());
            appointment.setServiceName(offering.getName());
            appointment.setServiceDurationMinutes(offering.getDurationMinutes());
            baseFee = offering.getPrice();
        }
        BigDecimal finalFee = baseFee;
        if (request.getPromoCode() != null && !request.getPromoCode().isBlank() && promoCouponRepository != null) {
            PromoCoupon coupon = promoCouponRepository.findByCodeIgnoreCase(request.getPromoCode().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Promo code '" + request.getPromoCode().trim().toUpperCase() + "' is not valid"));
            PromoCouponService.validateCouponUsable(coupon);
            BigDecimal discount = PromoCouponService.computeDiscountAmount(coupon, baseFee);
            coupon.setUsedCount(coupon.getUsedCount() + 1);
            promoCouponRepository.save(coupon);
            appointment.setPromoCode(coupon.getCode());
            appointment.setDiscountAmount(discount);
            finalFee = baseFee.subtract(discount).max(BigDecimal.ZERO);
        }
        appointment.setQuotedFee(finalFee);

        if (request.getIntakeNotes() != null && !request.getIntakeNotes().isBlank()) {
            appointment.setIntakeNotes(request.getIntakeNotes().trim());
        }
        if (request.getAttachmentDataUrl() != null && !request.getAttachmentDataUrl().isBlank()) {
            String rawDataUrl = request.getAttachmentDataUrl().trim();
            if (!rawDataUrl.startsWith("data:") || rawDataUrl.length() > 980_000) {
                throw new BadRequestException("Invalid or oversized attachment (maximum ~700KB base64 document)");
            }
            appointment.setAttachmentName(
                    request.getAttachmentName() != null && !request.getAttachmentName().isBlank()
                            ? request.getAttachmentName().trim()
                            : "pre-visit-report"
            );
            appointment.setAttachmentContentType(request.getAttachmentContentType());
            appointment.setAttachmentDataUrl(rawDataUrl);
        }

        Appointment saved = appointmentRepository.save(appointment);

        waitlistService.markWaitlistBookedIfPresent(customerId, provider.getId(), slot.getSlotDate());

        String tokenCode = formatTokenCode(saved.getTokenNumber());
        notificationService.sendNotification(
                customer,
                "Appointment Confirmed (" + saved.getBookingReference() + ")",
                "Your appointment with " + provider.getUser().getFullName() + " on " + slot.getSlotDate()
                        + " (" + slot.getStartTime() + " - " + slot.getEndTime() + ") is confirmed. Token "
                        + tokenCode + ".",
                NotificationType.BOOKING,
                saved.getId()
        );

        notificationService.sendNotification(
                provider.getUser(),
                "New Booking: Token " + tokenCode,
                customer.getFullName() + " booked " + slot.getSlotDate() + " (" + slot.getStartTime()
                        + " - " + slot.getEndTime() + "). Ref: " + saved.getBookingReference(),
                NotificationType.BOOKING,
                saved.getId()
        );

        eventPublisher.publishEvent(new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                saved.getId(),
                saved.getBookingReference(),
                customer.getFullName(),
                customer.getPhone(),
                provider.getUser().getFullName(),
                slot.getSlotDate(),
                slot.getStartTime(),
                customer.getEmail(),
                saved.getTokenNumber()
        ));

        logAudit(
                customer.getId(),
                customer.getEmail(),
                customer.getRole() != null ? customer.getRole().name() : "CUSTOMER",
                "APPOINTMENT_BOOKED",
                "APPOINTMENT",
                saved.getId(),
                saved.getBookingReference(),
                "Booked slot on " + slot.getSlotDate() + " at " + slot.getStartTime() + " with " + provider.getUser().getFullName()
        );
        publishRealtime(provider.getId(), slot.getSlotDate(), "APPOINTMENT_BOOKED");
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponseDto> getMyAppointments(Long customerId, AppointmentStatus status) {
        return appointmentRepository.findByCustomerIdWithDetails(customerId, status)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponseDto> getProviderAppointments(
            Long userId,
            LocalDate date,
            AppointmentStatus status
    ) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        return appointmentRepository.findByProviderIdWithDetails(provider.getId(), date, status)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public AppointmentResponseDto getAppointmentById(Long appointmentId, CustomUserDetails actor) {
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        verifyAccess(appointment, actor);
        return toDto(appointment);
    }

    @Transactional
    public AppointmentResponseDto cancelAppointment(Long appointmentId, CustomUserDetails actor) {
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        verifyAccess(appointment, actor);

        if (appointment.getStatus() != AppointmentStatus.BOOKED
                && appointment.getStatus() != AppointmentStatus.CHECKED_IN
                && appointment.getStatus() != AppointmentStatus.WAITING) {
            throw new ConflictException("Only BOOKED, CHECKED_IN, or WAITING appointments can be cancelled");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancelledAt(LocalDateTime.now());

        if (appointment.getPaymentStatus() == PaymentStatus.SUCCESS && appointment.getPaidAmount() != null) {
            PlatformPolicy policy = policyRepository != null
                    ? policyRepository.findById(PlatformPolicy.DEFAULT_ID).orElseGet(PlatformPolicy::new)
                    : new PlatformPolicy();
            int fullHours = policy.getFullRefundHoursThreshold();
            int latePercent = policy.getLateRefundPercent();
            LocalDateTime slotStartDt = LocalDateTime.of(
                    appointment.getTimeSlot().getSlotDate(),
                    appointment.getTimeSlot().getStartTime()
            );
            long hoursAhead = Duration.between(LocalDateTime.now(), slotStartDt).toHours();
            int pct;
            if (hoursAhead >= fullHours) {
                pct = 100;
            } else if (hoursAhead >= 0) {
                pct = latePercent;
            } else {
                pct = 0;
            }
            BigDecimal refundAmt = appointment.getPaidAmount()
                    .multiply(BigDecimal.valueOf(pct))
                    .divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
            appointment.setRefundPercent(pct);
            appointment.setRefundAmount(refundAmt);
            appointment.setRefundNote(
                    pct + "% refund (" + refundAmt + ") calculated for cancellation "
                            + Math.max(0, hoursAhead) + "h before slot (full >= " + fullHours + "h)."
            );
        }

        Appointment saved = appointmentRepository.save(appointment);

        TimeSlot slot = timeSlotRepository.findByIdForUpdate(appointment.getTimeSlot().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found"));

        int updatedBooked = Math.max(0, slot.getBookedCount() - 1);
        slot.setBookedCount(updatedBooked);
        if (slot.getStatus() == SlotStatus.FULL && updatedBooked < slot.getMaxCapacity()) {
            slot.setStatus(SlotStatus.AVAILABLE);
        }
        TimeSlot savedSlot = timeSlotRepository.save(slot);

        notificationService.sendNotification(
                appointment.getCustomer(),
                "Appointment Cancelled (" + appointment.getBookingReference() + ")",
                "Your appointment with " + appointment.getProvider().getUser().getFullName()
                        + " on " + savedSlot.getSlotDate() + " (" + savedSlot.getStartTime() + ") has been cancelled.",
                NotificationType.CANCELLATION,
                saved.getId()
        );

        if (savedSlot.getStatus() == SlotStatus.AVAILABLE && updatedBooked < savedSlot.getMaxCapacity()) {
            waitlistService.notifyNextEligibleCustomer(savedSlot);
        }

        eventPublisher.publishEvent(new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.CANCELLATION,
                saved.getId(),
                saved.getBookingReference(),
                saved.getCustomer().getFullName(),
                saved.getCustomer().getPhone(),
                saved.getProvider().getUser().getFullName(),
                savedSlot.getSlotDate(),
                savedSlot.getStartTime(),
                saved.getCustomer().getEmail(),
                saved.getTokenNumber()
        ));

        logAudit(
                actor.getId(),
                actor.getUsername(),
                actor.getRole() != null ? actor.getRole().name() : null,
                "APPOINTMENT_CANCELLED",
                "APPOINTMENT",
                saved.getId(),
                saved.getBookingReference(),
                "Cancelled appointment scheduled for " + savedSlot.getSlotDate() + " " + savedSlot.getStartTime()
        );
        publishRealtime(saved.getProvider().getId(), savedSlot.getSlotDate(), "APPOINTMENT_CANCELLED");
        return toDto(saved);
    }

    @Transactional
    public AppointmentResponseDto rescheduleAppointment(
            Long appointmentId,
            Long newTimeSlotId,
            CustomUserDetails actor
    ) {
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        verifyAccess(appointment, actor);

        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new ConflictException("Only BOOKED appointments can be rescheduled");
        }
        Long oldSlotId = appointment.getTimeSlot().getId();
        if (oldSlotId.equals(newTimeSlotId)) {
            throw new BadRequestException("Please select a different time slot to reschedule");
        }

        // Lock both slots in consistent ID order to prevent database deadlocks
        long firstLock = Math.min(oldSlotId, newTimeSlotId);
        long secondLock = Math.max(oldSlotId, newTimeSlotId);
        TimeSlot firstSlot = timeSlotRepository.findByIdForUpdate(firstLock)
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found with id: " + firstLock));
        TimeSlot secondSlot = timeSlotRepository.findByIdForUpdate(secondLock)
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found with id: " + secondLock));

        TimeSlot oldSlot = oldSlotId.equals(firstLock) ? firstSlot : secondSlot;
        TimeSlot newSlot = newTimeSlotId.equals(firstLock) ? firstSlot : secondSlot;
        Provider newProvider = newSlot.getProvider();

        if (!Boolean.TRUE.equals(newProvider.getIsAvailable())) {
            throw new ConflictException("The selected provider is currently not accepting appointments");
        }
        if (newSlot.getStatus() == SlotStatus.BLOCKED) {
            throw new ConflictException("The selected time slot is blocked");
        }
        if (newSlot.getStatus() == SlotStatus.FULL || newSlot.getBookedCount() >= newSlot.getMaxCapacity()) {
            throw new ConflictException("The selected time slot is already full");
        }

        LocalDate today = LocalDate.now();
        if (newSlot.getSlotDate().isBefore(today)
                || (newSlot.getSlotDate().equals(today) && newSlot.getEndTime().isBefore(LocalTime.now()))) {
            throw new BadRequestException("Cannot reschedule to a time slot that has already passed");
        }

        validateProviderScheduleRules(newProvider, newSlot);

        Long customerId = appointment.getCustomer().getId();
        if (appointmentRepository.existsCustomerTimeOverlapExcludingAppointment(
                customerId,
                newSlot.getSlotDate(),
                newSlot.getStartTime(),
                newSlot.getEndTime(),
                ACTIVE_STATUSES,
                appointment.getId()
        )) {
            throw new ConflictException("You already have another active appointment overlapping this time window");
        }

        int oldUpdatedBooked = Math.max(0, oldSlot.getBookedCount() - 1);
        oldSlot.setBookedCount(oldUpdatedBooked);
        if (oldSlot.getStatus() == SlotStatus.FULL && oldUpdatedBooked < oldSlot.getMaxCapacity()) {
            oldSlot.setStatus(SlotStatus.AVAILABLE);
        }
        TimeSlot savedOldSlot = timeSlotRepository.save(oldSlot);

        int newUpdatedBooked = newSlot.getBookedCount() + 1;
        newSlot.setBookedCount(newUpdatedBooked);
        if (newUpdatedBooked >= newSlot.getMaxCapacity()) {
            newSlot.setStatus(SlotStatus.FULL);
        }
        timeSlotRepository.save(newSlot);

        int maxToken = appointmentRepository.findMaxTokenNumberForProviderAndDate(
                newProvider.getId(), newSlot.getSlotDate()
        );
        appointment.setProvider(newProvider);
        appointment.setTimeSlot(newSlot);
        appointment.setTokenNumber(maxToken + 1);
        if (appointment.getQrToken() == null || appointment.getQrToken().isBlank()) {
            appointment.setQrToken(generateUniqueQrToken());
        }
        Appointment saved = appointmentRepository.save(appointment);

        if (savedOldSlot.getStatus() == SlotStatus.AVAILABLE
                && savedOldSlot.getBookedCount() < savedOldSlot.getMaxCapacity()) {
            waitlistService.notifyNextEligibleCustomer(savedOldSlot);
        }

        String tokenCode = formatTokenCode(saved.getTokenNumber());
        notificationService.sendNotification(
                saved.getCustomer(),
                "Appointment Rescheduled (" + saved.getBookingReference() + ")",
                "Your appointment has been rescheduled to " + newSlot.getSlotDate() + " ("
                        + newSlot.getStartTime() + " - " + newSlot.getEndTime() + ") with "
                        + newProvider.getUser().getFullName() + ". New Token " + tokenCode + ".",
                NotificationType.BOOKING,
                saved.getId()
        );

        eventPublisher.publishEvent(new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.RESCHEDULE,
                saved.getId(),
                saved.getBookingReference(),
                saved.getCustomer().getFullName(),
                saved.getCustomer().getPhone(),
                newProvider.getUser().getFullName(),
                newSlot.getSlotDate(),
                newSlot.getStartTime(),
                saved.getCustomer().getEmail(),
                saved.getTokenNumber()
        ));

        logAudit(
                actor.getId(),
                actor.getUsername(),
                actor.getRole() != null ? actor.getRole().name() : null,
                "APPOINTMENT_RESCHEDULED",
                "APPOINTMENT",
                saved.getId(),
                saved.getBookingReference(),
                "Rescheduled to " + newSlot.getSlotDate() + " " + newSlot.getStartTime() + " with " + newProvider.getUser().getFullName()
        );
        publishRealtime(newProvider.getId(), newSlot.getSlotDate(), "APPOINTMENT_RESCHEDULED");
        return toDto(saved);
    }

    private void validateProviderScheduleRules(Provider provider, TimeSlot slot) {
        if (holidayRepository != null
                && holidayRepository.existsByProviderIdAndHolidayDate(provider.getId(), slot.getSlotDate())) {
            throw new ConflictException("Provider is on holiday on " + slot.getSlotDate());
        }

        if (leaveRepository != null) {
            List<ProviderLeave> leaves = leaveRepository.findOverlappingLeaves(
                    provider.getId(), slot.getSlotDate(), slot.getSlotDate()
            );
            boolean onLeave = leaves.stream()
                    .anyMatch(l -> ProviderLeaveService.isTimeCoveredByLeave(l, slot));
            if (onLeave) {
                throw new ConflictException("Provider is on leave / unavailable on " + slot.getSlotDate());
            }
        }

        if (provider.getWorkingDays() != null && !provider.getWorkingDays().isBlank()) {
            Set<DayOfWeek> allowedDays = Arrays.stream(provider.getWorkingDays().split(","))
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
            if (!allowedDays.isEmpty() && !allowedDays.contains(slot.getSlotDate().getDayOfWeek())) {
                throw new ConflictException("Selected date falls on a non-working day for this provider");
            }
        }

        if (provider.getWorkStartTime() != null && slot.getStartTime().isBefore(provider.getWorkStartTime())) {
            throw new BadRequestException("Selected slot is outside provider working hours");
        }
        if (provider.getWorkEndTime() != null && slot.getEndTime().isAfter(provider.getWorkEndTime())) {
            throw new BadRequestException("Selected slot extends beyond provider working hours");
        }

        if (breakRepository != null) {
            List<ProviderBreak> breaks = breakRepository.findByProviderIdOrderByStartTimeAsc(provider.getId());
            boolean duringBreak = breaks.stream()
                    .anyMatch(br -> slot.getStartTime().isBefore(br.getEndTime())
                            && slot.getEndTime().isAfter(br.getStartTime()));
            if (duringBreak) {
                throw new ConflictException("Selected slot overlaps with provider break hours");
            }
        }

        if (provider.getMaxDailyAppointments() != null && provider.getMaxDailyAppointments() > 0) {
            long activeCount = appointmentRepository.countByProviderAndDateAndStatusIn(
                    provider.getId(), slot.getSlotDate(), ACTIVE_STATUSES
            );
            if (activeCount >= provider.getMaxDailyAppointments()) {
                throw new ConflictException("Provider has reached the maximum daily booking limit for " + slot.getSlotDate());
            }
        }
    }

    private void publishRealtime(Long providerId, LocalDate date, String eventType) {
        if (queueRealtimeService != null) {
            queueRealtimeService.publishQueueChanged(providerId, date, eventType);
        }
    }

    private void logAudit(
            Long actorId,
            String actorEmail,
            String actorRole,
            String actionType,
            String entityType,
            Long entityId,
            String ref,
            String details
    ) {
        if (auditLogService != null) {
            auditLogService.log(actorId, actorEmail, actorRole, actionType, entityType, entityId, ref, details);
        }
    }

    private void verifyAccess(Appointment appointment, CustomUserDetails actor) {
        boolean isAdmin = actor.getRole() == Role.ADMIN;
        boolean isCustomer = appointment.getCustomer().getId().equals(actor.getId());
        boolean isProvider = appointment.getProvider().getUser().getId().equals(actor.getId());
        if (!isAdmin && !isCustomer && !isProvider) {
            throw new AccessDeniedException("You do not have access to this appointment");
        }
    }

    private String generateUniqueReference(LocalDate slotDate) {
        String datePart = slotDate.format(DateTimeFormatter.BASIC_ISO_DATE);
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder suffix = new StringBuilder(4);
            for (int i = 0; i < 4; i++) {
                suffix.append(REF_CHARS.charAt(RANDOM.nextInt(REF_CHARS.length())));
            }
            String ref = "T9-" + datePart + "-" + suffix;
            if (!appointmentRepository.existsByBookingReference(ref)) {
                return ref;
            }
        }
        return "T9-" + datePart + "-" + System.currentTimeMillis() % 10000;
    }

    private String generateUniqueQrToken() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String formatTokenCode(Integer tokenNumber) {
        return tokenNumber != null ? String.format("A%03d", tokenNumber) : "A000";
    }

    public AppointmentResponseDto toDto(Appointment a) {
        AppointmentResponseDto dto = new AppointmentResponseDto();
        dto.setId(a.getId());
        dto.setBookingReference(a.getBookingReference());
        dto.setTokenNumber(a.getTokenNumber());
        dto.setTokenCode(formatTokenCode(a.getTokenNumber()));
        dto.setQrToken(a.getQrToken());
        dto.setQrCodePayload(a.getQrToken() != null ? "T9QR:" + a.getQrToken() : null);
        dto.setStatus(a.getStatus());
        dto.setQueuePriority(a.getQueuePriority());
        dto.setPriorityNote(a.getPriorityNote());
        dto.setReason(a.getReason());

        dto.setCustomerId(a.getCustomer().getId());
        dto.setCustomerName(a.getCustomer().getFullName());
        dto.setCustomerEmail(a.getCustomer().getEmail());
        dto.setCustomerPhone(a.getCustomer().getPhone());

        dto.setProviderId(a.getProvider().getId());
        dto.setProviderName(a.getProvider().getUser().getFullName());
        dto.setSpecialization(a.getProvider().getSpecialization());
        dto.setDepartmentOrCategory(a.getProvider().getDepartmentOrCategory());
        dto.setClinicOrLocation(a.getProvider().getClinicOrLocation());
        Branch effectiveBranch = a.getBranch() != null ? a.getBranch() : a.getProvider().getBranch();
        if (effectiveBranch != null) {
            dto.setBranchId(effectiveBranch.getId());
            dto.setBranchName(effectiveBranch.getName());
            dto.setBranchAddress(effectiveBranch.getAddress() + ", " + effectiveBranch.getCity());
        }
        dto.setConsultationFee(a.getProvider().getConsultationFee());
        dto.setPaymentStatus(a.getPaymentStatus());
        dto.setPaidAmount(a.getPaidAmount());
        dto.setAvgServiceMinutes(a.getProvider().getAvgServiceMinutes());

        dto.setTimeSlotId(a.getTimeSlot().getId());
        dto.setSlotDate(a.getTimeSlot().getSlotDate());
        dto.setStartTime(a.getTimeSlot().getStartTime());
        dto.setEndTime(a.getTimeSlot().getEndTime());

        dto.setCheckedInAt(a.getCheckedInAt());
        dto.setCompletedAt(a.getCompletedAt());
        dto.setCancelledAt(a.getCancelledAt());
        dto.setCreatedAt(a.getCreatedAt());
        dto.setHasReviewed(reviewRepository != null && reviewRepository.existsByAppointmentId(a.getId()));
        dto.setServiceOfferingId(a.getServiceOfferingId());
        dto.setServiceName(a.getServiceName());
        dto.setServiceDurationMinutes(a.getServiceDurationMinutes());
        dto.setQuotedFee(a.getQuotedFee());
        dto.setPromoCode(a.getPromoCode());
        dto.setDiscountAmount(a.getDiscountAmount());
        dto.setIntakeNotes(a.getIntakeNotes());
        dto.setAttachmentName(a.getAttachmentName());
        dto.setAttachmentContentType(a.getAttachmentContentType());
        dto.setAttachmentDataUrl(a.getAttachmentDataUrl());
        dto.setCompletionNotes(a.getCompletionNotes());
        dto.setFollowUpSuggestedDays(a.getFollowUpSuggestedDays());
        dto.setRefundPercent(a.getRefundPercent());
        dto.setRefundAmount(a.getRefundAmount());
        dto.setRefundNote(a.getRefundNote());
        dto.setVisitMode(a.getVisitMode());
        dto.setMeetingUrl(a.getMeetingUrl());
        dto.setDependentProfileId(a.getDependentProfileId());
        dto.setPatientName(a.getPatientName());
        dto.setPatientRelationship(a.getPatientRelationship());
        return dto;
    }

    @Transactional
    public RecurringBookingResultDto bookRecurringSeries(
            Long customerId,
            CreateRecurringAppointmentRequest request
    ) {
        TimeSlot baseSlot = timeSlotRepository.findByIdWithProvider(request.getTimeSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Base time slot not found"));
        String type = request.getRecurrenceType() != null
                ? request.getRecurrenceType().trim().toUpperCase()
                : "WEEKLY";
        int occurrences = request.getOccurrences() != null ? request.getOccurrences() : 3;

        List<AppointmentResponseDto> booked = new ArrayList<>();
        List<LocalDate> skipped = new ArrayList<>();
        LocalDate baseDate = baseSlot.getSlotDate();
        LocalTime targetStart = baseSlot.getStartTime();
        Long providerId = baseSlot.getProvider().getId();

        for (int i = 0; i < occurrences; i++) {
            LocalDate targetDate = switch (type) {
                case "BIWEEKLY" -> baseDate.plusWeeks(i * 2L);
                case "MONTHLY" -> baseDate.plusMonths(i);
                default -> baseDate.plusWeeks(i);
            };
            TimeSlot matchingSlot = timeSlotRepository
                    .findByProviderIdAndSlotDateOrderByStartTimeAsc(providerId, targetDate)
                    .stream()
                    .filter(s -> s.getStartTime().equals(targetStart)
                            && s.getStatus() == SlotStatus.AVAILABLE
                            && s.getBookedCount() < s.getMaxCapacity())
                    .findFirst()
                    .orElse(null);

            if (matchingSlot == null) {
                skipped.add(targetDate);
                continue;
            }

            CreateAppointmentRequest singleReq = new CreateAppointmentRequest();
            singleReq.setTimeSlotId(matchingSlot.getId());
            singleReq.setReason(request.getReason());
            singleReq.setServiceOfferingId(request.getServiceOfferingId());
            singleReq.setPromoCode(i == 0 ? request.getPromoCode() : null);
            singleReq.setIntakeNotes(request.getIntakeNotes());
            singleReq.setVisitMode(request.getVisitMode());
            singleReq.setDependentProfileId(request.getDependentProfileId());

            try {
                booked.add(bookAppointment(customerId, singleReq));
            } catch (RuntimeException ex) {
                skipped.add(targetDate);
            }
        }

        if (booked.isEmpty()) {
            throw new ConflictException(
                    "Could not book any sessions in this recurring series (slots may be unavailable, overlapping, or on provider holiday)."
            );
        }

        RecurringBookingResultDto result = new RecurringBookingResultDto();
        result.setRequestedCount(occurrences);
        result.setBookedCount(booked.size());
        result.setBookedAppointments(booked);
        result.setSkippedDates(skipped);
        result.setMessage("Booked " + booked.size() + " of " + occurrences + " recurring session(s)."
                + (skipped.isEmpty() ? "" : " Skipped unavailable date(s): " + skipped));
        return result;
    }

    public static String buildVirtualMeetingUrl(String bookingReference) {
        String cleanRef = bookingReference != null
                ? bookingReference.replaceAll("[^A-Za-z0-9]", "")
                : String.valueOf(System.currentTimeMillis());
        byte[] rnd = new byte[3];
        RANDOM.nextBytes(rnd);
        String suffix = Base64.getUrlEncoder().withoutPadding().encodeToString(rnd)
                .replaceAll("[^A-Za-z0-9]", "x");
        return "https://meet.jit.si/QueueFlow-" + cleanRef + "-" + suffix;
    }
}
