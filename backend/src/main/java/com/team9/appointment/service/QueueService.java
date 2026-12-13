package com.team9.appointment.service;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.queue.CompleteAppointmentRequest;
import com.team9.appointment.dto.queue.CustomerQueueTrackingDto;
import com.team9.appointment.dto.queue.KioskCheckInRequest;
import com.team9.appointment.dto.queue.KioskCheckInResponseDto;
import com.team9.appointment.dto.queue.ProviderQueueOverviewDto;
import com.team9.appointment.dto.queue.PublicQueueBoardDto;
import com.team9.appointment.dto.queue.QrCheckInRequest;
import com.team9.appointment.dto.queue.QrCheckInResponseDto;
import com.team9.appointment.dto.queue.QueueEntryDto;
import com.team9.appointment.dto.queue.QueuePauseRequest;
import com.team9.appointment.dto.queue.TransferQueueRequest;
import com.team9.appointment.dto.queue.WalkInBookingRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.entity.enums.QueuePriority;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.entity.enums.VisitMode;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.ProviderHolidayRepository;
import com.team9.appointment.repository.ProviderLeaveRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QueueService {

    public static final List<AppointmentStatus> ACTIVE_QUEUE_STATUSES = List.of(
            AppointmentStatus.SERVING,
            AppointmentStatus.IN_PROGRESS,
            AppointmentStatus.CHECKED_IN,
            AppointmentStatus.WAITING,
            AppointmentStatus.BOOKED
    );

    private static final List<AppointmentStatus> FINISHED_STATUSES = List.of(
            AppointmentStatus.COMPLETED,
            AppointmentStatus.NO_SHOW,
            AppointmentStatus.CANCELLED
    );

    private static final String REF_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppointmentRepository appointmentRepository;
    private final ProviderRepository providerRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final WaitlistService waitlistService;
    private final ApplicationEventPublisher eventPublisher;
    private final QueueRealtimeService queueRealtimeService;
    private final ProviderReviewRepository reviewRepository;
    private final AuditLogService auditLogService;
    private LoyaltyService loyaltyService;
    private ProviderHolidayRepository holidayRepository;
    private ProviderLeaveRepository leaveRepository;

    public QueueService(
            AppointmentRepository appointmentRepository,
            ProviderRepository providerRepository,
            TimeSlotRepository timeSlotRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            NotificationService notificationService,
            WaitlistService waitlistService,
            ApplicationEventPublisher eventPublisher,
            QueueRealtimeService queueRealtimeService,
            ProviderReviewRepository reviewRepository,
            AuditLogService auditLogService
    ) {
        this.appointmentRepository = appointmentRepository;
        this.providerRepository = providerRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
        this.waitlistService = waitlistService;
        this.eventPublisher = eventPublisher;
        this.queueRealtimeService = queueRealtimeService;
        this.reviewRepository = reviewRepository;
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setLoyaltyService(LoyaltyService loyaltyService) {
        this.loyaltyService = loyaltyService;
    }

    @Autowired(required = false)
    public void setScheduleRepositories(
            ProviderHolidayRepository holidayRepository,
            ProviderLeaveRepository leaveRepository
    ) {
        this.holidayRepository = holidayRepository;
        this.leaveRepository = leaveRepository;
    }

    @Transactional(readOnly = true)
    public List<CustomerQueueTrackingDto> getCustomerQueueTracking(Long customerId) {
        List<Appointment> myActive = appointmentRepository.findActiveByCustomerIdWithDetails(
                customerId,
                ACTIVE_QUEUE_STATUSES
        );

        List<CustomerQueueTrackingDto> results = new ArrayList<>();
        for (Appointment appt : myActive) {
            results.add(buildCustomerTracking(appt));
        }
        return results;
    }

    @Transactional(readOnly = true)
    public CustomerQueueTrackingDto getAppointmentQueueTracking(Long appointmentId, CustomUserDetails actor) {
        Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        verifyAccess(appt, actor);
        return buildCustomerTracking(appt);
    }

    @Transactional(readOnly = true)
    public ProviderQueueOverviewDto getProviderQueue(Long userId, LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        List<Appointment> active = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(
                        provider.getId(), targetDate, ACTIVE_QUEUE_STATUSES
                )
        );
        List<Appointment> finished = appointmentRepository.findByProviderAndDateAndStatusIn(
                provider.getId(), targetDate, FINISHED_STATUSES
        );

        int configuredAvg = provider.getAvgServiceMinutes() != null ? provider.getAvgServiceMinutes() : 15;
        int effectiveAvg = computeEffectiveServiceMinutes(provider);

        Integer servingToken = active.stream()
                .filter(a -> isServingStatus(a.getStatus()))
                .map(Appointment::getTokenNumber)
                .findFirst()
                .orElse(null);

        List<QueueEntryDto> activeEntries = new ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            Appointment appt = active.get(i);
            int position = i + 1;
            int peopleAhead = i;
            int waitMins = computeEstimatedWaitMinutes(active, i, effectiveAvg);
            activeEntries.add(toQueueEntry(appt, position, peopleAhead, waitMins));
        }

        List<QueueEntryDto> finishedEntries = finished.stream()
                .map(a -> toQueueEntry(a, null, null, 0))
                .toList();

        int completedCount = (int) finished.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
                .count();
        int waitingCount = (int) active.stream()
                .filter(a -> isCheckedInOrWaiting(a.getStatus()))
                .count();
        int checkedInCount = waitingCount;

        ProviderQueueOverviewDto overview = new ProviderQueueOverviewDto();
        overview.setProviderId(provider.getId());
        overview.setProviderName(provider.getUser().getFullName());
        overview.setSpecialization(provider.getSpecialization());
        overview.setDate(targetDate);
        overview.setAvgServiceMinutes(configuredAvg);
        overview.setEffectiveServiceMinutes(effectiveAvg);
        overview.setProviderAvailable(Boolean.TRUE.equals(provider.getIsAvailable()));
        overview.setQueuePaused(provider.getQueuePaused());
        overview.setQueuePauseMessage(provider.getQueuePauseMessage());
        overview.setCurrentlyServingToken(servingToken);
        overview.setCurrentlyServingTokenCode(servingToken != null ? formatTokenCode(servingToken) : null);
        overview.setTotalInQueue(activeEntries.size());
        overview.setWaitingCount(waitingCount);
        overview.setCheckedInCount(checkedInCount);
        overview.setCompletedCount(completedCount);
        overview.setLastUpdatedAt(LocalDateTime.now());
        overview.setActiveQueue(activeEntries);
        overview.setFinishedEntries(finishedEntries);
        return overview;
    }

    @Transactional
    public QueueEntryDto checkInAppointment(Long appointmentId, CustomUserDetails actor) {
        return updateAppointmentStatus(appointmentId, AppointmentStatus.CHECKED_IN, actor);
    }

    @Transactional
    public QueueEntryDto checkInByBookingReference(String bookingReference, CustomUserDetails actor) {
        if (bookingReference == null || bookingReference.trim().isEmpty()) {
            throw new BadRequestException("Booking reference is required");
        }
        Appointment appt = appointmentRepository.findByBookingReferenceWithDetails(bookingReference.trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No appointment found with booking reference: " + bookingReference.trim()
                ));
        verifyProviderOrAdmin(appt, actor);
        if (appt.getStatus() != AppointmentStatus.BOOKED) {
            throw new ConflictException("Appointment is already " + appt.getStatus());
        }
        if (!appt.getTimeSlot().getSlotDate().equals(LocalDate.now())) {
            throw new BadRequestException("Appointment is scheduled for " + appt.getTimeSlot().getSlotDate()
                    + ", not today (" + LocalDate.now() + ")");
        }
        return updateAppointmentStatus(appt.getId(), AppointmentStatus.CHECKED_IN, actor);
    }

    @Transactional
    public QrCheckInResponseDto checkInByQr(QrCheckInRequest request, CustomUserDetails actor) {
        String rawPayload = request != null && request.getQrPayload() != null ? request.getQrPayload().trim() : "";
        if (rawPayload.isEmpty()) {
            throw new BadRequestException("QR code payload cannot be empty");
        }

        // Strict secure token extraction (never accepts raw user JSON/PII)
        String qrToken = rawPayload.startsWith("T9QR:") ? rawPayload.substring(5).trim() : rawPayload;
        if (qrToken.isEmpty() || qrToken.startsWith("{") || qrToken.length() < 8) {
            throw new BadRequestException("Invalid QR code format. Please scan an authentic QueueFlow digital pass.");
        }

        Appointment appt = appointmentRepository.findByQrTokenWithDetails(qrToken)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid QR code: matching appointment was not found"));

        verifyProviderOrAdmin(appt, actor);

        LocalDate today = LocalDate.now();
        if (!appt.getTimeSlot().getSlotDate().equals(today)) {
            throw new BadRequestException(
                    "Invalid check-in date: appointment is scheduled for "
                            + appt.getTimeSlot().getSlotDate() + ", not today (" + today + ")"
            );
        }

        if (appt.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ConflictException("Cannot check in: this appointment has been cancelled");
        }
        if (appt.getStatus() == AppointmentStatus.COMPLETED || appt.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new ConflictException("Cannot check in: appointment is already " + appt.getStatus());
        }
        if (appt.getStatus() == AppointmentStatus.CHECKED_IN
                || appt.getStatus() == AppointmentStatus.WAITING
                || isServingStatus(appt.getStatus())) {
            throw new ConflictException(
                    "Duplicate check-in rejected: Token "
                            + formatTokenCode(appt.getTokenNumber())
                            + " is already checked in."
            );
        }

        appt.setStatus(AppointmentStatus.CHECKED_IN);
        appt.setCheckedInAt(LocalDateTime.now());
        Appointment saved = appointmentRepository.save(appt);

        sendQueueStatusNotification(saved, AppointmentStatus.CHECKED_IN);
        publishSmsEvent(saved, AppointmentSmsEvent.EventType.CHECK_IN, null);
        notifyApproachingCustomers(saved.getProvider().getId(), today);
        if (auditLogService != null) {
            auditLogService.log(actor, "QR_CHECK_IN", "APPOINTMENT", saved.getId(), saved.getBookingReference(),
                    "QR check-in completed for Token " + formatTokenCode(saved.getTokenNumber()));
        }
        publishRealtime(saved.getProvider().getId(), today, "QR_CHECK_IN");

        // Recompute live queue position for digital pass display
        List<Appointment> dayQueue = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(
                        saved.getProvider().getId(), today, ACTIVE_QUEUE_STATUSES
                )
        );
        int effectiveAvg = computeEffectiveServiceMinutes(saved.getProvider());
        Integer servingToken = dayQueue.stream()
                .filter(a -> isServingStatus(a.getStatus()))
                .map(Appointment::getTokenNumber)
                .findFirst()
                .orElse(null);

        QueueEntryDto liveEntry = toQueueEntry(saved, 1, 0, 0);
        for (int i = 0; i < dayQueue.size(); i++) {
            if (dayQueue.get(i).getId().equals(saved.getId())) {
                int waitMins = computeEstimatedWaitMinutes(dayQueue, i, effectiveAvg);
                liveEntry = toQueueEntry(saved, i + 1, i, waitMins);
                break;
            }
        }

        String tokenCode = formatTokenCode(saved.getTokenNumber());
        QrCheckInResponseDto response = new QrCheckInResponseDto();
        response.setStatusMessage("Check-in Successful! Token " + tokenCode + " has been added to the queue.");
        response.setAppointment(toAppointmentDto(saved));
        response.setQueueEntry(liveEntry);
        response.setCurrentlyServingToken(servingToken);
        response.setCurrentlyServingTokenCode(servingToken != null ? formatTokenCode(servingToken) : null);
        response.setCheckedInAt(saved.getCheckedInAt());
        response.setLastUpdatedAt(LocalDateTime.now());
        return response;
    }

    @Transactional
    public QueueEntryDto createWalkInBooking(WalkInBookingRequest request, CustomUserDetails actor) {
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(request.getTimeSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found"));

        Provider provider = slot.getProvider();
        boolean isAdmin = actor.getRole() == Role.ADMIN;
        boolean isOwner = provider.getUser().getId().equals(actor.getId());
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("You can only add walk-in visitors to your own time slots");
        }
        if (slot.getStatus() == SlotStatus.BLOCKED) {
            throw new ConflictException("This time slot is blocked");
        }
        if (slot.getStatus() == SlotStatus.FULL || slot.getBookedCount() >= slot.getMaxCapacity()) {
            throw new ConflictException("This time slot is already full");
        }
        LocalDate today = LocalDate.now();
        if (slot.getSlotDate().isBefore(today)
                || (slot.getSlotDate().equals(today) && slot.getEndTime().isBefore(LocalTime.now()))) {
            throw new BadRequestException("Cannot add walk-in to a past time slot");
        }

        User customer = resolveOrCreateWalkInCustomer(request);

        int nextBooked = slot.getBookedCount() + 1;
        slot.setBookedCount(nextBooked);
        if (nextBooked >= slot.getMaxCapacity()) {
            slot.setStatus(SlotStatus.FULL);
        }
        timeSlotRepository.save(slot);

        int maxToken = appointmentRepository.findMaxTokenNumberForProviderAndDate(provider.getId(), slot.getSlotDate());
        Appointment appt = new Appointment();
        appt.setBookingReference(generateUniqueReference(slot.getSlotDate()));
        appt.setQrToken(generateUniqueQrToken());
        appt.setCustomer(customer);
        appt.setProvider(provider);
        appt.setTimeSlot(slot);
        appt.setBranch(provider.getBranch());
        appt.setTokenNumber(maxToken + 1);
        appt.setStatus(AppointmentStatus.CHECKED_IN);
        appt.setCheckedInAt(LocalDateTime.now());
        appt.setReason(request.getReason() != null && !request.getReason().isBlank()
                ? "Walk-in: " + request.getReason().trim()
                : "Walk-in visit");
        VisitMode walkInMode = request.getVisitMode() != null ? request.getVisitMode() : VisitMode.IN_PERSON;
        appt.setVisitMode(walkInMode);
        if (walkInMode == VisitMode.VIRTUAL) {
            appt.setMeetingUrl(AppointmentService.buildVirtualMeetingUrl(appt.getBookingReference()));
        }

        Appointment saved = appointmentRepository.save(appt);

        String realEmail = customer.getEmail().endsWith("@guest.team9.local") ? null : customer.getEmail();
        eventPublisher.publishEvent(new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                saved.getId(),
                saved.getBookingReference(),
                customer.getFullName(),
                customer.getPhone(),
                provider.getUser().getFullName(),
                slot.getSlotDate(),
                slot.getStartTime(),
                realEmail,
                saved.getTokenNumber()
        ));

        notifyApproachingCustomers(provider.getId(), slot.getSlotDate());
        if (auditLogService != null) {
            auditLogService.log(actor, "WALK_IN_CREATED", "APPOINTMENT", saved.getId(), saved.getBookingReference(),
                    "Added walk-in " + customer.getFullName() + " (Token " + formatTokenCode(saved.getTokenNumber()) + ")");
        }
        publishRealtime(provider.getId(), slot.getSlotDate(), "WALK_IN_ADDED");
        return toQueueEntry(saved, null, null, 0);
    }

    private User resolveOrCreateWalkInCustomer(WalkInBookingRequest request) {
        String rawEmail = request.getCustomerEmail() != null ? request.getCustomerEmail().trim().toLowerCase() : "";
        if (!rawEmail.isEmpty()) {
            return userRepository.findByEmail(rawEmail).orElseGet(() -> createGuestUser(
                    request.getCustomerName().trim(),
                    rawEmail,
                    request.getCustomerPhone()
            ));
        }
        String guestEmail = "walkin-" + UUID.randomUUID().toString().substring(0, 8) + "@guest.team9.local";
        return createGuestUser(request.getCustomerName().trim(), guestEmail, request.getCustomerPhone());
    }

    private User createGuestUser(String name, String email, String phone) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPhone(phone != null && !phone.trim().isEmpty() ? phone.trim() : null);
        u.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        u.setRole(Role.CUSTOMER);
        u.setIsActive(true);
        return userRepository.save(u);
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

    @Transactional
    public QueueEntryDto selfCheckInAppointment(Long appointmentId, Long customerId) {
        Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        if (!appt.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You can only check in for your own appointment");
        }
        if (appt.getStatus() != AppointmentStatus.BOOKED) {
            throw new ConflictException("Only BOOKED appointments can be checked in");
        }
        if (!appt.getTimeSlot().getSlotDate().equals(LocalDate.now())) {
            throw new BadRequestException("Self check-in is available on the day of your appointment ("
                    + appt.getTimeSlot().getSlotDate() + ")");
        }

        appt.setStatus(AppointmentStatus.CHECKED_IN);
        appt.setCheckedInAt(LocalDateTime.now());
        Appointment saved = appointmentRepository.save(appt);
        sendQueueStatusNotification(saved, AppointmentStatus.CHECKED_IN);
        publishSmsEvent(saved, AppointmentSmsEvent.EventType.CHECK_IN, null);
        notifyApproachingCustomers(saved.getProvider().getId(), saved.getTimeSlot().getSlotDate());
        publishRealtime(saved.getProvider().getId(), saved.getTimeSlot().getSlotDate(), "SELF_CHECK_IN");
        return toQueueEntry(saved, null, null, 0);
    }

    @Transactional(readOnly = true)
    public PublicQueueBoardDto getPublicQueueBoard(Long providerId, LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        Provider provider = providerRepository.findByIdWithUser(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found with id: " + providerId));

        List<Appointment> active = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(
                        provider.getId(), targetDate, ACTIVE_QUEUE_STATUSES
                )
        );
        int configuredAvg = provider.getAvgServiceMinutes() != null ? provider.getAvgServiceMinutes() : 15;
        int effectiveAvg = computeEffectiveServiceMinutes(provider);

        Integer servingToken = active.stream()
                .filter(a -> isServingStatus(a.getStatus()))
                .map(Appointment::getTokenNumber)
                .findFirst()
                .orElse(null);

        List<PublicQueueBoardDto.PublicQueueItem> items = new ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            Appointment a = active.get(i);
            PublicQueueBoardDto.PublicQueueItem item = new PublicQueueBoardDto.PublicQueueItem();
            item.setTokenNumber(a.getTokenNumber());
            item.setTokenCode(formatTokenCode(a.getTokenNumber()));
            item.setBookingReference(a.getBookingReference());
            item.setDisplayName(maskCustomerName(a.getCustomer().getFullName()));
            item.setStartTime(a.getTimeSlot().getStartTime());
            item.setStatus(a.getStatus());
            item.setQueuePriority(a.getQueuePriority());
            item.setQueuePosition(i + 1);
            item.setEstimatedWaitMinutes(computeEstimatedWaitMinutes(active, i, effectiveAvg));
            items.add(item);
        }

        PublicQueueBoardDto board = new PublicQueueBoardDto();
        board.setProviderId(provider.getId());
        board.setProviderName(provider.getUser().getFullName());
        board.setSpecialization(provider.getSpecialization());
        board.setClinicOrLocation(provider.getClinicOrLocation());
        board.setDate(targetDate);
        board.setAvgServiceMinutes(configuredAvg);
        board.setEffectiveServiceMinutes(effectiveAvg);
        board.setProviderAvailable(Boolean.TRUE.equals(provider.getIsAvailable()));
        board.setQueuePaused(provider.getQueuePaused());
        board.setQueuePauseMessage(provider.getQueuePauseMessage());
        board.setCurrentlyServingToken(servingToken);
        board.setCurrentlyServingTokenCode(servingToken != null ? formatTokenCode(servingToken) : null);
        board.setWaitingCount(items.size());
        board.setLastUpdatedAt(LocalDateTime.now());
        board.setEntries(items);
        return board;
    }

    private String maskCustomerName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "Guest";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0];
        }
        return parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }

    @Transactional
    public QueueEntryDto completeAppointment(Long appointmentId, CustomUserDetails actor) {
        return completeAppointment(appointmentId, null, actor);
    }

    @Transactional
    public QueueEntryDto completeAppointment(
            Long appointmentId,
            CompleteAppointmentRequest request,
            CustomUserDetails actor
    ) {
        if (request != null) {
            Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));
            verifyProviderOrAdmin(appt, actor);
            if (request.getCompletionNotes() != null && !request.getCompletionNotes().isBlank()) {
                appt.setCompletionNotes(request.getCompletionNotes().trim());
            }
            if (request.getFollowUpSuggestedDays() != null) {
                appt.setFollowUpSuggestedDays(request.getFollowUpSuggestedDays());
            }
            appointmentRepository.save(appt);
        }
        return updateAppointmentStatus(appointmentId, AppointmentStatus.COMPLETED, actor);
    }

    @Transactional
    public ProviderQueueOverviewDto pauseProviderQueue(
            Long userId,
            QueuePauseRequest request,
            CustomUserDetails actor
    ) {
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        boolean paused = Boolean.TRUE.equals(request.getPaused());
        provider.setQueuePaused(paused);
        provider.setQueuePauseMessage(
                paused && request.getMessage() != null && !request.getMessage().isBlank()
                        ? request.getMessage().trim()
                        : (paused ? "Queue temporarily paused by provider" : null)
        );
        providerRepository.save(provider);

        if (auditLogService != null && actor != null) {
            auditLogService.log(
                    actor,
                    paused ? "QUEUE_PAUSED" : "QUEUE_RESUMED",
                    "PROVIDER",
                    provider.getId(),
                    "PRV-" + provider.getId(),
                    paused ? "Paused queue: " + provider.getQueuePauseMessage() : "Resumed active queue"
            );
        }
        publishRealtime(provider.getId(), LocalDate.now(), "QUEUE_PAUSE_UPDATED");
        return getProviderQueue(userId, LocalDate.now());
    }

    @Transactional
    public KioskCheckInResponseDto kioskCheckIn(KioskCheckInRequest request) {
        LocalDate today = LocalDate.now();
        Appointment appt = null;

        String qr = request != null && request.getQrPayload() != null ? request.getQrPayload().trim() : "";
        String ref = request != null && request.getBookingReference() != null ? request.getBookingReference().trim() : "";
        String phone = request != null && request.getPhone() != null ? request.getPhone().replaceAll("\\D", "") : "";

        if (!qr.isEmpty()) {
            String token = qr.startsWith("T9QR:") ? qr.substring(5).trim() : qr;
            if (token.isEmpty() || token.startsWith("{") || token.length() < 8) {
                throw new BadRequestException("Invalid QR code format. Please scan an authentic QueueFlow pass.");
            }
            appt = appointmentRepository.findByQrTokenWithDetails(token)
                    .orElseThrow(() -> new ResourceNotFoundException("No appointment matched that QR pass."));
        } else if (!ref.isEmpty()) {
            appt = appointmentRepository.findByBookingReferenceWithDetails(ref)
                    .orElseThrow(() -> new ResourceNotFoundException("No booking found for reference: " + ref));
        } else if (phone.length() >= 7) {
            String tail = phone.length() > 10 ? phone.substring(phone.length() - 10) : phone;
            List<Appointment> todayAppts = appointmentRepository.findAllBySlotDateWithDetails(today);
            appt = todayAppts.stream()
                    .filter(a -> ACTIVE_QUEUE_STATUSES.contains(a.getStatus()))
                    .filter(a -> {
                        String custPhone = a.getCustomer().getPhone() != null
                                ? a.getCustomer().getPhone().replaceAll("\\D", "")
                                : "";
                        return !custPhone.isEmpty() && custPhone.endsWith(tail);
                    })
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No active appointment today matched phone ending in " + tail));
        } else {
            throw new BadRequestException("Scan a QR pass, enter a booking reference, or enter your mobile number.");
        }

        if (appt.getStatus() == AppointmentStatus.CANCELLED || appt.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new ConflictException("This appointment is " + appt.getStatus() + " and cannot check in.");
        }
        if (appt.getStatus() == AppointmentStatus.COMPLETED) {
            throw new ConflictException("This appointment is already completed.");
        }
        if (!appt.getTimeSlot().getSlotDate().equals(today)) {
            throw new BadRequestException("Self-service kiosk check-in is only available on " + appt.getTimeSlot().getSlotDate());
        }

        boolean newlyCheckedIn = false;
        if (appt.getStatus() == AppointmentStatus.BOOKED) {
            appt.setStatus(AppointmentStatus.CHECKED_IN);
            appt.setCheckedInAt(LocalDateTime.now());
            appt = appointmentRepository.save(appt);
            newlyCheckedIn = true;
            sendQueueStatusNotification(appt, AppointmentStatus.CHECKED_IN);
            publishSmsEvent(appt, AppointmentSmsEvent.EventType.CHECK_IN, null);
            notifyApproachingCustomers(appt.getProvider().getId(), today);
            publishRealtime(appt.getProvider().getId(), today, "KIOSK_CHECK_IN");
        }

        List<Appointment> dayQueue = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(
                        appt.getProvider().getId(), today, ACTIVE_QUEUE_STATUSES
                )
        );
        int effectiveAvg = computeEffectiveServiceMinutes(appt.getProvider());
        int pos = 1;
        int wait = 0;
        for (int i = 0; i < dayQueue.size(); i++) {
            if (dayQueue.get(i).getId().equals(appt.getId())) {
                pos = i + 1;
                wait = computeEstimatedWaitMinutes(dayQueue, i, effectiveAvg);
                break;
            }
        }

        String tokenCode = formatTokenCode(appt.getTokenNumber());
        KioskCheckInResponseDto dto = new KioskCheckInResponseDto();
        dto.setStatusMessage(
                newlyCheckedIn
                        ? "Welcome " + maskCustomerName(appt.getCustomer().getFullName()) + "! Checked in for Token " + tokenCode
                        : "Token " + tokenCode + " is already " + appt.getStatus()
        );
        dto.setBookingReference(appt.getBookingReference());
        dto.setTokenCode(tokenCode);
        dto.setStatus(appt.getStatus());
        dto.setCustomerDisplayName(maskCustomerName(appt.getCustomer().getFullName()));
        dto.setProviderName(appt.getProvider().getUser().getFullName());
        dto.setSpecialization(appt.getProvider().getSpecialization());
        dto.setSlotDate(appt.getTimeSlot().getSlotDate());
        dto.setStartTime(appt.getTimeSlot().getStartTime());
        dto.setQueuePosition(pos);
        dto.setEstimatedWaitMinutes(wait);
        return dto;
    }

    @Transactional
    public QueueEntryDto updateAppointmentPriority(
            Long appointmentId,
            QueuePriority priority,
            String note,
            CustomUserDetails actor
    ) {
        if (priority == null) {
            throw new BadRequestException("Priority level is required");
        }
        Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));
        verifyProviderOrAdmin(appt, actor);

        if (FINISHED_STATUSES.contains(appt.getStatus())) {
            throw new ConflictException("Cannot change queue priority for a " + appt.getStatus() + " appointment");
        }

        QueuePriority oldPriority = appt.getQueuePriority();
        LocalDate slotDate = appt.getTimeSlot().getSlotDate();
        Long providerId = appt.getProvider().getId();

        List<Appointment> beforeQueue = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(providerId, slotDate, ACTIVE_QUEUE_STATUSES)
        );
        Map<Long, Integer> oldPosMap = new HashMap<>();
        for (int i = 0; i < beforeQueue.size(); i++) {
            oldPosMap.put(beforeQueue.get(i).getId(), i + 1);
        }

        appt.setQueuePriority(priority);
        appt.setPriorityNote(note != null && !note.isBlank() ? note.trim() : null);
        Appointment saved = appointmentRepository.save(appt);

        List<Appointment> afterQueue = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(providerId, slotDate, ACTIVE_QUEUE_STATUSES)
        );
        int effectiveAvg = computeEffectiveServiceMinutes(saved.getProvider());

        QueueEntryDto resultDto = toQueueEntry(saved, null, null, 0);
        for (int i = 0; i < afterQueue.size(); i++) {
            Appointment item = afterQueue.get(i);
            int newPos = i + 1;
            int waitMins = computeEstimatedWaitMinutes(afterQueue, i, effectiveAvg);
            if (item.getId().equals(saved.getId())) {
                resultDto = toQueueEntry(item, newPos, i, waitMins);
            }

            Integer oldPos = oldPosMap.get(item.getId());
            if (item.getId().equals(saved.getId())) {
                notificationService.sendNotification(
                        item.getCustomer(),
                        "Queue Priority Updated (" + formatTokenCode(item.getTokenNumber()) + ")",
                        "Your appointment priority is now " + priority + ". Current queue position: #" + newPos
                                + (waitMins > 0 ? " (~" + waitMins + " mins)." : "."),
                        NotificationType.QUEUE_UPDATE,
                        item.getId()
                );
            } else if (oldPos != null && oldPos != newPos && !isServingStatus(item.getStatus())) {
                notificationService.sendNotification(
                        item.getCustomer(),
                        "Queue Order Updated (" + formatTokenCode(item.getTokenNumber()) + ")",
                        "Due to a " + priority + " case in " + saved.getProvider().getUser().getFullName()
                                + "'s queue, your position shifted from #" + oldPos + " to #" + newPos
                                + " (est. ~" + waitMins + " mins).",
                        NotificationType.QUEUE_UPDATE,
                        item.getId()
                );
            }
        }

        if (auditLogService != null) {
            auditLogService.log(
                    actor,
                    "QUEUE_PRIORITY_UPDATED",
                    "APPOINTMENT",
                    saved.getId(),
                    saved.getBookingReference(),
                    "Priority changed " + oldPriority + " -> " + priority
                            + (saved.getPriorityNote() != null ? " (" + saved.getPriorityNote() + ")" : "")
            );
        }
        publishRealtime(providerId, slotDate, "QUEUE_PRIORITY_UPDATED");
        return resultDto;
    }

    @Transactional
    public QueueEntryDto transferAppointmentQueue(
            Long appointmentId,
            TransferQueueRequest request,
            CustomUserDetails actor
    ) {
        Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));
        verifyProviderOrAdmin(appt, actor);

        if (FINISHED_STATUSES.contains(appt.getStatus())) {
            throw new ConflictException("Cannot transfer a " + appt.getStatus() + " appointment");
        }
        if (isServingStatus(appt.getStatus())) {
            throw new ConflictException("Cannot transfer an appointment that is currently being served");
        }

        Provider oldProvider = appt.getProvider();
        Provider targetProvider = providerRepository.findByIdWithUser(request.getTargetProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Target provider not found"));
        if (targetProvider.getId().equals(oldProvider.getId())) {
            throw new BadRequestException("Select a different provider to transfer this queue ticket");
        }
        if (!Boolean.TRUE.equals(targetProvider.getUser().getIsActive())
                || !Boolean.TRUE.equals(targetProvider.getIsAvailable())) {
            throw new ConflictException("Target provider is currently unavailable to receive transferred queue visitors");
        }

        TimeSlot oldSlot = appt.getTimeSlot();
        LocalDate slotDate = oldSlot.getSlotDate();

        if (holidayRepository != null && holidayRepository.existsByProviderIdAndHolidayDate(targetProvider.getId(), slotDate)) {
            throw new ConflictException("Target provider has a marked holiday on " + slotDate);
        }
        if (leaveRepository != null
                && !leaveRepository.findOverlappingLeaves(targetProvider.getId(), slotDate, slotDate).isEmpty()) {
            throw new ConflictException("Target provider is on approved leave on " + slotDate);
        }

        TimeSlot targetSlot;
        if (request.getTargetTimeSlotId() != null) {
            targetSlot = timeSlotRepository.findByIdForUpdate(request.getTargetTimeSlotId())
                    .orElseThrow(() -> new ResourceNotFoundException("Target time slot not found"));
            if (!targetSlot.getProvider().getId().equals(targetProvider.getId())) {
                throw new BadRequestException("Selected time slot does not belong to target provider");
            }
            if (!targetSlot.getSlotDate().equals(slotDate)) {
                throw new BadRequestException("Transfer target slot must match appointment date " + slotDate);
            }
            if (targetSlot.getStatus() == SlotStatus.BLOCKED
                    || targetSlot.getBookedCount() >= targetSlot.getMaxCapacity()) {
                throw new ConflictException("Selected target slot is full or blocked");
            }
        } else {
            List<TimeSlot> candidates = timeSlotRepository
                    .findByProviderIdAndSlotDateOrderByStartTimeAsc(targetProvider.getId(), slotDate);
            LocalTime nowTime = LocalTime.now();
            TimeSlot open = candidates.stream()
                    .filter(s -> s.getStatus() == SlotStatus.AVAILABLE
                            && s.getBookedCount() < s.getMaxCapacity()
                            && (!slotDate.equals(LocalDate.now()) || s.getEndTime().isAfter(nowTime)))
                    .findFirst()
                    .orElseGet(() -> candidates.stream()
                            .filter(s -> s.getStatus() != SlotStatus.BLOCKED && s.getBookedCount() < s.getMaxCapacity())
                            .findFirst()
                            .orElse(null));

            if (open != null) {
                targetSlot = timeSlotRepository.findByIdForUpdate(open.getId()).orElse(open);
            } else if (!timeSlotRepository.existsOverlappingSlot(
                    targetProvider.getId(), slotDate, oldSlot.getStartTime(), oldSlot.getEndTime())) {
                TimeSlot adHoc = new TimeSlot();
                adHoc.setProvider(targetProvider);
                adHoc.setSlotDate(slotDate);
                adHoc.setStartTime(oldSlot.getStartTime());
                adHoc.setEndTime(oldSlot.getEndTime());
                adHoc.setMaxCapacity(1);
                adHoc.setBookedCount(0);
                adHoc.setStatus(SlotStatus.AVAILABLE);
                targetSlot = timeSlotRepository.save(adHoc);
            } else {
                TimeSlot fallback = candidates.stream()
                        .filter(s -> s.getStatus() != SlotStatus.BLOCKED)
                        .findFirst()
                        .orElseThrow(() -> new ConflictException(
                                "Target provider has only blocked slots on " + slotDate
                        ));
                targetSlot = timeSlotRepository.findByIdForUpdate(fallback.getId()).orElse(fallback);
                targetSlot.setMaxCapacity(targetSlot.getBookedCount() + 1);
            }
        }

        releaseSlotSeat(oldSlot.getId());

        int nextBooked = targetSlot.getBookedCount() + 1;
        targetSlot.setBookedCount(nextBooked);
        targetSlot.setStatus(nextBooked >= targetSlot.getMaxCapacity() ? SlotStatus.FULL : SlotStatus.AVAILABLE);
        timeSlotRepository.save(targetSlot);

        int nextToken = appointmentRepository.findMaxTokenNumberForProviderAndDate(targetProvider.getId(), slotDate) + 1;
        String oldTokenCode = formatTokenCode(appt.getTokenNumber());
        String newTokenCode = formatTokenCode(nextToken);

        appt.setProvider(targetProvider);
        appt.setBranch(targetProvider.getBranch());
        appt.setTimeSlot(targetSlot);
        appt.setTokenNumber(nextToken);
        appt.setSkippedCount(0);
        if (request.getReason() != null && !request.getReason().isBlank()) {
            appt.setPriorityNote("Transferred: " + request.getReason().trim());
        }
        Appointment saved = appointmentRepository.save(appt);

        notificationService.sendNotification(
                saved.getCustomer(),
                "Queue Transferred — New Token " + newTokenCode,
                "Your appointment (" + saved.getBookingReference() + ") has been transferred from "
                        + oldProvider.getUser().getFullName() + " to " + targetProvider.getUser().getFullName()
                        + " for " + targetSlot.getStartTime() + ". Your new token is " + newTokenCode + ".",
                NotificationType.QUEUE_UPDATE,
                saved.getId()
        );
        notificationService.sendNotification(
                targetProvider.getUser(),
                "Transferred Visitor Added — Token " + newTokenCode,
                saved.getCustomer().getFullName() + " (" + saved.getBookingReference()
                        + ") was transferred into your queue from " + oldProvider.getUser().getFullName() + ".",
                NotificationType.QUEUE_UPDATE,
                saved.getId()
        );

        notifyApproachingCustomers(oldProvider.getId(), slotDate);
        notifyApproachingCustomers(targetProvider.getId(), slotDate);

        if (auditLogService != null) {
            auditLogService.log(
                    actor,
                    "QUEUE_TRANSFERRED",
                    "APPOINTMENT",
                    saved.getId(),
                    saved.getBookingReference(),
                    "Transferred from " + oldProvider.getUser().getFullName() + " (" + oldTokenCode + ") to "
                            + targetProvider.getUser().getFullName() + " (" + newTokenCode + ")"
            );
        }

        publishRealtime(oldProvider.getId(), slotDate, "QUEUE_TRANSFERRED_OUT");
        publishRealtime(targetProvider.getId(), slotDate, "QUEUE_TRANSFERRED_IN");

        List<Appointment> targetQueue = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(
                        targetProvider.getId(), slotDate, ACTIVE_QUEUE_STATUSES
                )
        );
        int effectiveAvg = computeEffectiveServiceMinutes(targetProvider);
        for (int i = 0; i < targetQueue.size(); i++) {
            if (targetQueue.get(i).getId().equals(saved.getId())) {
                return toQueueEntry(targetQueue.get(i), i + 1, i, computeEstimatedWaitMinutes(targetQueue, i, effectiveAvg));
            }
        }
        return toQueueEntry(saved, null, null, 0);
    }

    @Transactional
    public QueueEntryDto skipAppointment(Long appointmentId, CustomUserDetails actor) {
        Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));
        verifyProviderOrAdmin(appt, actor);

        if (appt.getStatus() != AppointmentStatus.BOOKED
                && appt.getStatus() != AppointmentStatus.CHECKED_IN
                && appt.getStatus() != AppointmentStatus.WAITING) {
            throw new ConflictException("Only waiting or checked-in appointments can be skipped");
        }

        int currentSkips = appt.getSkippedCount() != null ? appt.getSkippedCount() : 0;
        appt.setSkippedCount(currentSkips + 1);
        if (appt.getStatus() == AppointmentStatus.CHECKED_IN) {
            appt.setStatus(AppointmentStatus.WAITING);
        }
        Appointment saved = appointmentRepository.save(appt);

        notificationService.sendNotification(
                saved.getCustomer(),
                "Queue Turn Adjusted — Token " + formatTokenCode(saved.getTokenNumber()),
                "Your token was temporarily skipped and placed behind the next waiting visitor in "
                        + saved.getProvider().getUser().getFullName() + "'s queue.",
                NotificationType.QUEUE_UPDATE,
                saved.getId()
        );

        notifyApproachingCustomers(saved.getProvider().getId(), saved.getTimeSlot().getSlotDate());
        if (auditLogService != null) {
            auditLogService.log(actor, "APPOINTMENT_SKIPPED", "APPOINTMENT", saved.getId(), saved.getBookingReference(),
                    "Skipped Token " + formatTokenCode(saved.getTokenNumber()) + " in waiting queue");
        }
        publishRealtime(saved.getProvider().getId(), saved.getTimeSlot().getSlotDate(), "APPOINTMENT_SKIPPED");
        return toQueueEntry(saved, null, null, 0);
    }

    @Transactional
    public QueueEntryDto callNextCustomer(Long userId, LocalDate date, CustomUserDetails actor) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        Provider provider = providerRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));

        List<Appointment> active = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(
                        provider.getId(), targetDate, ACTIVE_QUEUE_STATUSES
                )
        );
        if (active.isEmpty()) {
            throw new ConflictException("No customers waiting in the queue for " + targetDate);
        }

        // Complete any currently serving appointment first
        for (Appointment appt : active) {
            if (isServingStatus(appt.getStatus())) {
                appt.setStatus(AppointmentStatus.COMPLETED);
                if (appt.getStartedAt() == null) {
                    appt.setStartedAt(appt.getCheckedInAt() != null ? appt.getCheckedInAt() : LocalDateTime.now().minusMinutes(1));
                }
                appt.setCompletedAt(LocalDateTime.now());
                appointmentRepository.save(appt);
                sendQueueStatusNotification(appt, AppointmentStatus.COMPLETED);
                publishSmsEvent(appt, AppointmentSmsEvent.EventType.COMPLETED, null);
                if (loyaltyService != null) {
                    loyaltyService.awardForCompletedAppointment(appt);
                }
            }
        }

        // Prefer already checked-in / waiting customers first, then booked
        Appointment next = active.stream()
                .filter(a -> isCheckedInOrWaiting(a.getStatus()))
                .findFirst()
                .orElseGet(() -> active.stream()
                        .filter(a -> a.getStatus() == AppointmentStatus.BOOKED)
                        .findFirst()
                        .orElse(null));

        if (next == null) {
            publishRealtime(provider.getId(), targetDate, "CALL_NEXT_IDLE");
            throw new ConflictException("Current consultation completed; no more customers waiting in queue.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (next.getCheckedInAt() == null) {
            next.setCheckedInAt(now);
        }
        next.setStartedAt(now);
        next.setStatus(AppointmentStatus.SERVING);
        Appointment saved = appointmentRepository.save(next);

        sendQueueStatusNotification(saved, AppointmentStatus.SERVING);
        publishSmsEvent(saved, AppointmentSmsEvent.EventType.SERVING, 0);
        notifyApproachingCustomers(provider.getId(), targetDate);
        if (auditLogService != null) {
            auditLogService.log(actor, "CALL_NEXT", "APPOINTMENT", saved.getId(), saved.getBookingReference(),
                    "Called next Token " + formatTokenCode(saved.getTokenNumber()));
        }
        publishRealtime(provider.getId(), targetDate, "CALL_NEXT");
        return toQueueEntry(saved, 1, 0, 0);
    }

    @Transactional
    public QueueEntryDto updateAppointmentStatus(
            Long appointmentId,
            AppointmentStatus targetStatus,
            CustomUserDetails actor
    ) {
        Appointment appt = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        verifyProviderOrAdmin(appt, actor);

        AppointmentStatus current = appt.getStatus();
        if (current == targetStatus) {
            return toQueueEntry(appt, null, null, 0);
        }

        validateStatusTransition(current, targetStatus);

        LocalDate slotDate = appt.getTimeSlot().getSlotDate();
        LocalDateTime now = LocalDateTime.now();

        if (isServingStatus(targetStatus)) {
            boolean alreadyServing = hasAnotherServingAppointment(appt.getProvider().getId(), slotDate, appt.getId());
            if (alreadyServing) {
                throw new ConflictException(
                        "Another customer is currently being served for this date. Mark them COMPLETED first."
                );
            }
            if (appt.getCheckedInAt() == null) {
                appt.setCheckedInAt(now);
            }
            appt.setStartedAt(now);
        } else if (isCheckedInOrWaiting(targetStatus)) {
            if (appt.getCheckedInAt() == null) {
                appt.setCheckedInAt(now);
            }
        } else if (targetStatus == AppointmentStatus.COMPLETED) {
            if (appt.getCheckedInAt() == null) {
                appt.setCheckedInAt(now);
            }
            if (appt.getStartedAt() == null) {
                appt.setStartedAt(appt.getCheckedInAt());
            }
            appt.setCompletedAt(now);
        } else if (targetStatus == AppointmentStatus.CANCELLED) {
            appt.setCancelledAt(now);
            TimeSlot freedSlot = releaseSlotSeat(appt.getTimeSlot().getId());
            if (freedSlot.getStatus() == SlotStatus.AVAILABLE
                    && freedSlot.getBookedCount() < freedSlot.getMaxCapacity()) {
                waitlistService.notifyNextEligibleCustomer(freedSlot);
            }
        }

        appt.setStatus(targetStatus);
        Appointment saved = appointmentRepository.save(appt);
        sendQueueStatusNotification(saved, targetStatus);

        if (targetStatus == AppointmentStatus.CHECKED_IN) {
            publishSmsEvent(saved, AppointmentSmsEvent.EventType.CHECK_IN, null);
        } else if (isServingStatus(targetStatus)) {
            publishSmsEvent(saved, AppointmentSmsEvent.EventType.SERVING, 0);
        } else if (targetStatus == AppointmentStatus.COMPLETED) {
            publishSmsEvent(saved, AppointmentSmsEvent.EventType.COMPLETED, null);
            if (loyaltyService != null) {
                loyaltyService.awardForCompletedAppointment(saved);
            }
        } else if (targetStatus == AppointmentStatus.CANCELLED) {
            publishSmsEvent(saved, AppointmentSmsEvent.EventType.CANCELLATION, null);
        }

        notifyApproachingCustomers(saved.getProvider().getId(), slotDate);
        if (auditLogService != null) {
            auditLogService.log(actor, "QUEUE_STATUS_CHANGED", "APPOINTMENT", saved.getId(), saved.getBookingReference(),
                    "Changed status from " + current.name() + " to " + targetStatus.name());
        }
        publishRealtime(saved.getProvider().getId(), slotDate, "STATUS_" + targetStatus.name());
        return toQueueEntry(saved, null, null, 0);
    }

    private boolean hasAnotherServingAppointment(Long providerId, LocalDate date, Long excludeId) {
        return appointmentRepository.existsByProviderIdAndTimeSlotSlotDateAndStatusAndIdNot(
                providerId, date, AppointmentStatus.SERVING, excludeId
        ) || appointmentRepository.existsByProviderIdAndTimeSlotSlotDateAndStatusAndIdNot(
                providerId, date, AppointmentStatus.IN_PROGRESS, excludeId
        );
    }

    private void notifyApproachingCustomers(Long providerId, LocalDate date) {
        List<Appointment> active = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(providerId, date, ACTIVE_QUEUE_STATUSES)
        );
        for (int i = 0; i < active.size(); i++) {
            Appointment candidate = active.get(i);
            if (!isCheckedInOrWaiting(candidate.getStatus())) {
                continue;
            }
            if (i == 1 || i == 2) {
                String tokenCode = formatTokenCode(candidate.getTokenNumber());
                notificationService.sendNotification(
                        candidate.getCustomer(),
                        "Your Turn Is Approaching — Token " + tokenCode,
                        "There are only " + i + " people ahead of you for "
                                + candidate.getProvider().getUser().getFullName() + ". Please be ready!",
                        NotificationType.QUEUE_UPDATE,
                        candidate.getId()
                );
                publishSmsEvent(candidate, AppointmentSmsEvent.EventType.APPROACHING, i);
            }
        }
    }

    private void publishSmsEvent(Appointment appt, AppointmentSmsEvent.EventType type, Integer peopleAhead) {
        String realEmail = appt.getCustomer().getEmail() != null
                && !appt.getCustomer().getEmail().endsWith("@guest.team9.local")
                ? appt.getCustomer().getEmail()
                : null;
        eventPublisher.publishEvent(new AppointmentSmsEvent(
                type,
                appt.getId(),
                appt.getBookingReference(),
                appt.getCustomer().getFullName(),
                appt.getCustomer().getPhone(),
                appt.getProvider().getUser().getFullName(),
                appt.getTimeSlot().getSlotDate(),
                appt.getTimeSlot().getStartTime(),
                realEmail,
                appt.getTokenNumber(),
                peopleAhead
        ));
    }

    private void publishRealtime(Long providerId, LocalDate date, String eventType) {
        if (queueRealtimeService != null) {
            queueRealtimeService.publishQueueChanged(providerId, date, eventType);
        }
    }

    private void sendQueueStatusNotification(Appointment appt, AppointmentStatus targetStatus) {
        String providerName = appt.getProvider().getUser().getFullName();
        String tokenCode = formatTokenCode(appt.getTokenNumber());
        switch (targetStatus) {
            case CHECKED_IN, WAITING -> notificationService.sendNotification(
                    appt.getCustomer(),
                    "Checked In — Token " + tokenCode,
                    "You are checked in with " + providerName + ". Track your live queue position in Queue Tracking.",
                    NotificationType.QUEUE_UPDATE,
                    appt.getId()
            );
            case SERVING, IN_PROGRESS -> notificationService.sendNotification(
                    appt.getCustomer(),
                    "It's Your Turn! Token " + tokenCode,
                    providerName + " is ready to serve you now (Ref: " + appt.getBookingReference() + ").",
                    NotificationType.QUEUE_UPDATE,
                    appt.getId()
            );
            case COMPLETED -> notificationService.sendNotification(
                    appt.getCustomer(),
                    "Appointment Completed",
                    "Your appointment (" + appt.getBookingReference() + ") with " + providerName + " is completed.",
                    NotificationType.QUEUE_UPDATE,
                    appt.getId()
            );
            case CANCELLED -> notificationService.sendNotification(
                    appt.getCustomer(),
                    "Appointment Cancelled",
                    "Your appointment (" + appt.getBookingReference() + ") with " + providerName + " was cancelled.",
                    NotificationType.CANCELLATION,
                    appt.getId()
            );
            case NO_SHOW -> notificationService.sendNotification(
                    appt.getCustomer(),
                    "Marked as No-Show",
                    "Your appointment (" + appt.getBookingReference() + ") with " + providerName + " was marked as No-Show.",
                    NotificationType.QUEUE_UPDATE,
                    appt.getId()
            );
            default -> {
            }
        }
    }

    private TimeSlot releaseSlotSeat(Long slotId) {
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found"));
        int updatedBooked = Math.max(0, slot.getBookedCount() - 1);
        slot.setBookedCount(updatedBooked);
        if (slot.getStatus() == SlotStatus.FULL && updatedBooked < slot.getMaxCapacity()) {
            slot.setStatus(SlotStatus.AVAILABLE);
        }
        return timeSlotRepository.save(slot);
    }

    private void validateStatusTransition(AppointmentStatus current, AppointmentStatus target) {
        boolean valid = switch (current) {
            case BOOKED -> target == AppointmentStatus.CHECKED_IN
                    || target == AppointmentStatus.WAITING
                    || target == AppointmentStatus.SERVING
                    || target == AppointmentStatus.IN_PROGRESS
                    || target == AppointmentStatus.CANCELLED
                    || target == AppointmentStatus.NO_SHOW;
            case CHECKED_IN, WAITING -> target == AppointmentStatus.WAITING
                    || target == AppointmentStatus.CHECKED_IN
                    || target == AppointmentStatus.SERVING
                    || target == AppointmentStatus.IN_PROGRESS
                    || target == AppointmentStatus.COMPLETED
                    || target == AppointmentStatus.CANCELLED
                    || target == AppointmentStatus.NO_SHOW;
            case SERVING, IN_PROGRESS -> target == AppointmentStatus.COMPLETED
                    || target == AppointmentStatus.NO_SHOW;
            case COMPLETED, CANCELLED, NO_SHOW -> false;
        };

        if (!valid) {
            throw new BadRequestException(
                    "Invalid status transition from " + current + " to " + target
            );
        }
    }

    public int computeEffectiveServiceMinutes(Provider provider) {
        int configured = provider.getAvgServiceMinutes() != null && provider.getAvgServiceMinutes() > 0
                ? provider.getAvgServiceMinutes()
                : 15;
        List<Appointment> recentCompleted = appointmentRepository.findRecentCompletedWithDurationByProvider(
                provider.getId(), PageRequest.of(0, 20)
        );
        if (recentCompleted == null || recentCompleted.isEmpty()) {
            return configured;
        }
        List<Long> durations = recentCompleted.stream()
                .filter(a -> a.getStartedAt() != null && a.getCompletedAt() != null)
                .map(a -> Duration.between(a.getStartedAt(), a.getCompletedAt()).toMinutes())
                .filter(mins -> mins >= 1 && mins <= 180)
                .toList();

        if (durations.size() < 2) {
            return configured;
        }
        double historicalAvg = durations.stream().mapToLong(Long::longValue).average().orElse(configured);
        int blended = (int) Math.round(0.6 * historicalAvg + 0.4 * configured);
        return Math.max(1, blended);
    }

    public int computeEstimatedWaitMinutes(List<Appointment> sortedQueue, int targetIndex, int effectiveAvgMinutes) {
        if (targetIndex <= 0 || sortedQueue == null || targetIndex >= sortedQueue.size()) {
            return 0;
        }
        Appointment target = sortedQueue.get(targetIndex);
        if (isServingStatus(target.getStatus())) {
            return 0;
        }
        Appointment head = sortedQueue.get(0);
        if (isServingStatus(head.getStatus()) && head.getStartedAt() != null) {
            long elapsed = Math.max(0, Duration.between(head.getStartedAt(), LocalDateTime.now()).toMinutes());
            int remainingForCurrent = (int) Math.max(1, effectiveAvgMinutes - elapsed);
            return remainingForCurrent + ((targetIndex - 1) * effectiveAvgMinutes);
        }
        return targetIndex * effectiveAvgMinutes;
    }

    private CustomerQueueTrackingDto buildCustomerTracking(Appointment appt) {
        Provider provider = appt.getProvider();
        LocalDate slotDate = appt.getTimeSlot().getSlotDate();
        int configuredAvg = provider.getAvgServiceMinutes() != null ? provider.getAvgServiceMinutes() : 15;
        int effectiveAvg = computeEffectiveServiceMinutes(provider);

        List<Appointment> dayQueue = sortQueue(
                appointmentRepository.findByProviderAndDateAndStatusIn(
                        provider.getId(), slotDate, ACTIVE_QUEUE_STATUSES
                )
        );

        Integer servingToken = dayQueue.stream()
                .filter(a -> isServingStatus(a.getStatus()))
                .map(Appointment::getTokenNumber)
                .findFirst()
                .orElse(null);

        Integer position = null;
        Integer peopleAhead = null;
        Integer estimatedWait = 0;

        for (int i = 0; i < dayQueue.size(); i++) {
            if (dayQueue.get(i).getId().equals(appt.getId())) {
                position = i + 1;
                peopleAhead = i;
                estimatedWait = computeEstimatedWaitMinutes(dayQueue, i, effectiveAvg);
                break;
            }
        }

        // Predictive Queue Intelligence: historical variance, delay overrun, time-of-day & no-show pattern
        List<Appointment> recentCompleted = appointmentRepository.findRecentCompletedWithDurationByProvider(
                provider.getId(), PageRequest.of(0, 30)
        );
        List<Long> historicalDurations = recentCompleted == null
                ? List.of()
                : recentCompleted.stream()
                        .filter(a -> a.getStartedAt() != null && a.getCompletedAt() != null)
                        .map(a -> Duration.between(a.getStartedAt(), a.getCompletedAt()).toMinutes())
                        .filter(mins -> mins >= 1 && mins <= 180)
                        .toList();
        int sampleCount = historicalDurations.size();

        int delayOffsetMinutes = 0;
        LocalDateTime nowDt = LocalDateTime.now();
        if (!dayQueue.isEmpty()) {
            Appointment head = dayQueue.get(0);
            if (isServingStatus(head.getStatus()) && head.getStartedAt() != null) {
                long elapsed = Math.max(0, Duration.between(head.getStartedAt(), nowDt).toMinutes());
                if (elapsed > effectiveAvg) {
                    delayOffsetMinutes = (int) Math.min(30, elapsed - effectiveAvg);
                }
            }
        }

        long totalProviderAppts = appointmentRepository.countByProviderId(provider.getId());
        long noShowCount = appointmentRepository.countByProviderIdAndStatus(provider.getId(), AppointmentStatus.NO_SHOW);
        double noShowFactor = 1.0;
        if (totalProviderAppts >= 5) {
            double rate = (double) noShowCount / totalProviderAppts;
            // Dampens predicted wait slightly only when enough history shows consistent no-shows (capped at 0.85)
            noShowFactor = Math.max(0.85, Math.round((1.0 - (rate * 0.5)) * 100.0) / 100.0);
        }

        LocalTime slotStart = appt.getTimeSlot().getStartTime();
        double todFactor = (slotStart != null && slotStart.getHour() >= 10 && slotStart.getHour() < 13) ? 1.10 : 1.0;

        boolean available = Boolean.TRUE.equals(provider.getIsAvailable()) && !Boolean.TRUE.equals(provider.getQueuePaused());
        int aheadSafe = peopleAhead != null ? peopleAhead : 0;
        int adjustedCenter = isServingStatus(appt.getStatus())
                ? 0
                : (int) Math.max(0, Math.round((estimatedWait + delayOffsetMinutes) * noShowFactor * todFactor));

        double spread = 0.0;
        if (sampleCount >= 2) {
            double mean = historicalDurations.stream().mapToLong(Long::longValue).average().orElse(effectiveAvg);
            double variance = historicalDurations.stream()
                    .mapToDouble(d -> Math.pow(d - mean, 2))
                    .average()
                    .orElse(0.0);
            spread = Math.sqrt(variance);
        }
        int halfWindow = isServingStatus(appt.getStatus())
                ? 0
                : Math.max(4, Math.min(20, (int) Math.round(Math.max(4.0, (aheadSafe * Math.max(2.0, spread)) * 0.35))));
        int minWait = isServingStatus(appt.getStatus()) ? 0 : Math.max(0, adjustedCenter - Math.max(2, halfWindow / 2));
        int maxWait = isServingStatus(appt.getStatus()) ? 0 : Math.max(minWait + 3, adjustedCenter + halfWindow);

        LocalTime referenceNow = LocalTime.now();
        LocalTime anchorClock = slotDate.isAfter(LocalDate.now())
                ? (slotStart != null ? slotStart : referenceNow)
                : (slotStart != null && slotStart.isAfter(referenceNow) && aheadSafe == 0 ? slotStart : referenceNow);
        LocalTime predictedStart = anchorClock.plusMinutes(minWait);
        LocalTime predictedEnd = anchorClock.plusMinutes(maxWait);

        String confidence = sampleCount >= 10 ? "HIGH" : (sampleCount >= 3 ? "MODERATE" : "LOW (Limited History)");
        DateTimeFormatter clockFmt = DateTimeFormatter.ofPattern("h:mm a");
        String windowText;
        if (!available) {
            windowText = "Provider is temporarily paused; predicted start window will recalculate upon resume.";
        } else if (isServingStatus(appt.getStatus())) {
            windowText = "Your turn is active now — please proceed to the consultation room.";
        } else {
            windowText = "Your appointment is expected to begin between "
                    + predictedStart.format(clockFmt)
                    + " and "
                    + predictedEnd.format(clockFmt)
                    + ".";
        }

        String waitNote;
        if (!available) {
            waitNote = "Provider is currently paused; waiting times will resume once availability re-opens.";
        } else if (isServingStatus(appt.getStatus())) {
            waitNote = "It is currently your turn! Please proceed to the consultation room.";
        } else {
            waitNote = "Statistical prediction from "
                    + aheadSafe + " ahead, ~" + effectiveAvg + " min blended duration"
                    + (delayOffsetMinutes > 0 ? ", +" + delayOffsetMinutes + "m live delay buffer" : "")
                    + " (" + sampleCount + " historical visits analyzed).";
        }

        CustomerQueueTrackingDto dto = new CustomerQueueTrackingDto();
        dto.setAppointmentId(appt.getId());
        dto.setBookingReference(appt.getBookingReference());
        dto.setTokenNumber(appt.getTokenNumber());
        dto.setTokenCode(formatTokenCode(appt.getTokenNumber()));
        dto.setProviderId(provider.getId());
        dto.setProviderName(provider.getUser().getFullName());
        dto.setSpecialization(provider.getSpecialization());
        dto.setClinicOrLocation(provider.getClinicOrLocation());
        dto.setSlotDate(slotDate);
        dto.setStartTime(slotStart);
        dto.setEndTime(appt.getTimeSlot().getEndTime());
        dto.setStatus(appt.getStatus());
        dto.setQueuePriority(appt.getQueuePriority());
        dto.setPriorityNote(appt.getPriorityNote());
        dto.setQueuePosition(position);
        dto.setPeopleAhead(peopleAhead);
        dto.setEstimatedWaitMinutes(estimatedWait);
        dto.setEstimatedWaitMinMinutes(minWait);
        dto.setEstimatedWaitMaxMinutes(maxWait);
        dto.setPredictedStartTime(predictedStart);
        dto.setPredictedWindowEndTime(predictedEnd);
        dto.setPredictionWindowText(windowText);
        dto.setPredictionConfidence(confidence);
        dto.setHistoricalSampleCount(sampleCount);
        dto.setDelayAdjustedMinutes(delayOffsetMinutes);
        dto.setNoShowAdjustedFactor(noShowFactor);
        dto.setAvgServiceMinutes(configuredAvg);
        dto.setEffectiveServiceMinutes(effectiveAvg);
        dto.setProviderAvailable(available);
        dto.setQueuePaused(provider.getQueuePaused());
        dto.setQueuePauseMessage(provider.getQueuePauseMessage());
        dto.setCurrentlyServingToken(servingToken);
        dto.setCurrentlyServingTokenCode(servingToken != null ? formatTokenCode(servingToken) : null);
        dto.setTotalInQueue(dayQueue.size());
        dto.setLastUpdatedAt(nowDt);
        dto.setEstimatedWaitNote(waitNote);
        dto.setVisitMode(appt.getVisitMode());
        dto.setMeetingUrl(appt.getMeetingUrl());
        dto.setDependentProfileId(appt.getDependentProfileId());
        dto.setPatientName(appt.getPatientName());
        dto.setPatientRelationship(appt.getPatientRelationship());
        return dto;
    }

    public List<Appointment> sortQueue(List<Appointment> appointments) {
        return appointments.stream()
                .sorted(Comparator
                        .comparingInt((Appointment a) -> statusPriority(a.getStatus()))
                        .thenComparingInt(a -> isServingStatus(a.getStatus()) ? 0 : queuePriorityRank(a.getQueuePriority()))
                        .thenComparingInt(a -> a.getSkippedCount() != null ? a.getSkippedCount() : 0)
                        .thenComparing(a -> a.getTimeSlot().getStartTime())
                        .thenComparingInt(Appointment::getTokenNumber))
                .toList();
    }

    private int queuePriorityRank(QueuePriority priority) {
        if (priority == null) return 2;
        return switch (priority) {
            case EMERGENCY -> 0;
            case PRIORITY -> 1;
            case NORMAL -> 2;
        };
    }

    private int statusPriority(AppointmentStatus status) {
        return switch (status) {
            case SERVING, IN_PROGRESS -> 0;
            case CHECKED_IN, WAITING -> 1;
            case BOOKED -> 2;
            default -> 3;
        };
    }

    public static boolean isServingStatus(AppointmentStatus status) {
        return status == AppointmentStatus.SERVING || status == AppointmentStatus.IN_PROGRESS;
    }

    public static boolean isCheckedInOrWaiting(AppointmentStatus status) {
        return status == AppointmentStatus.CHECKED_IN || status == AppointmentStatus.WAITING;
    }

    public static String formatTokenCode(Integer tokenNumber) {
        return tokenNumber != null ? String.format("A%03d", tokenNumber) : "A000";
    }

    private QueueEntryDto toQueueEntry(
            Appointment a,
            Integer position,
            Integer peopleAhead,
            Integer estimatedWaitMinutes
    ) {
        QueueEntryDto dto = new QueueEntryDto();
        dto.setAppointmentId(a.getId());
        dto.setBookingReference(a.getBookingReference());
        dto.setTokenNumber(a.getTokenNumber());
        dto.setTokenCode(formatTokenCode(a.getTokenNumber()));
        dto.setCustomerName(a.getCustomer().getFullName());
        dto.setCustomerPhone(a.getCustomer().getPhone());
        dto.setSlotDate(a.getTimeSlot().getSlotDate());
        dto.setStartTime(a.getTimeSlot().getStartTime());
        dto.setEndTime(a.getTimeSlot().getEndTime());
        dto.setStatus(a.getStatus());
        dto.setQueuePriority(a.getQueuePriority());
        dto.setPriorityNote(a.getPriorityNote());
        dto.setQueuePosition(position);
        dto.setPeopleAhead(peopleAhead);
        dto.setEstimatedWaitMinutes(estimatedWaitMinutes);
        dto.setSkippedCount(a.getSkippedCount() != null ? a.getSkippedCount() : 0);
        dto.setReason(a.getReason());
        dto.setCheckedInAt(a.getCheckedInAt());
        dto.setStartedAt(a.getStartedAt());
        dto.setCompletedAt(a.getCompletedAt());
        dto.setServiceName(a.getServiceName());
        dto.setIntakeNotes(a.getIntakeNotes());
        dto.setHasAttachment(a.getAttachmentDataUrl() != null && !a.getAttachmentDataUrl().isBlank());
        dto.setAttachmentName(a.getAttachmentName());
        dto.setAttachmentContentType(a.getAttachmentContentType());
        dto.setAttachmentDataUrl(a.getAttachmentDataUrl());
        dto.setCompletionNotes(a.getCompletionNotes());
        dto.setFollowUpSuggestedDays(a.getFollowUpSuggestedDays());
        dto.setVisitMode(a.getVisitMode());
        dto.setMeetingUrl(a.getMeetingUrl());
        dto.setDependentProfileId(a.getDependentProfileId());
        dto.setPatientName(a.getPatientName());
        dto.setPatientRelationship(a.getPatientRelationship());
        dto.setQrToken(a.getQrToken());
        dto.setQrCodePayload(a.getQrToken() != null ? "T9QR:" + a.getQrToken() : null);
        dto.setProviderId(a.getProvider().getId());
        dto.setProviderName(a.getProvider().getUser().getFullName());
        dto.setSpecialization(a.getProvider().getSpecialization());
        dto.setDepartmentOrCategory(a.getProvider().getDepartmentOrCategory());
        dto.setClinicOrLocation(a.getProvider().getClinicOrLocation());
        return dto;
    }

    private AppointmentResponseDto toAppointmentDto(Appointment a) {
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

    private void verifyAccess(Appointment appointment, CustomUserDetails actor) {
        boolean isAdmin = actor.getRole() == Role.ADMIN;
        boolean isCustomer = appointment.getCustomer().getId().equals(actor.getId());
        boolean isProvider = appointment.getProvider().getUser().getId().equals(actor.getId());
        if (!isAdmin && !isCustomer && !isProvider) {
            throw new AccessDeniedException("You do not have access to this appointment");
        }
    }

    private void verifyProviderOrAdmin(Appointment appointment, CustomUserDetails actor) {
        boolean isAdmin = actor.getRole() == Role.ADMIN;
        boolean isOwnerProvider = appointment.getProvider().getUser().getId().equals(actor.getId());
        if (!isAdmin && !isOwnerProvider) {
            throw new AccessDeniedException("Only the assigned provider or admin can update queue status");
        }
    }
}
