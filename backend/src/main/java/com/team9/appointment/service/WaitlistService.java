package com.team9.appointment.service;

import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.dto.waitlist.JoinWaitlistRequest;
import com.team9.appointment.dto.waitlist.WaitlistResponseDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.WaitingList;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.entity.enums.SlotStatus;
import com.team9.appointment.entity.enums.WaitingListStatus;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.TimeSlotRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.repository.WaitingListRepository;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WaitlistService {

    private static final List<WaitingListStatus> ACTIVE_WAITLIST = List.of(
            WaitingListStatus.WAITING,
            WaitingListStatus.NOTIFIED
    );

    private static final List<AppointmentStatus> ACTIVE_APPT_STATUSES = List.of(
            AppointmentStatus.BOOKED,
            AppointmentStatus.CHECKED_IN,
            AppointmentStatus.WAITING,
            AppointmentStatus.SERVING,
            AppointmentStatus.IN_PROGRESS
    );

    private static final String REF_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Value("${app.waitlist.offer-minutes:10}")
    private long offerExpiryMinutes = 10;

    private final WaitingListRepository waitingListRepository;
    private final ProviderRepository providerRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;
    private final QueueRealtimeService queueRealtimeService;
    private final AuditLogService auditLogService;

    public WaitlistService(
            WaitingListRepository waitingListRepository,
            ProviderRepository providerRepository,
            TimeSlotRepository timeSlotRepository,
            UserRepository userRepository,
            AppointmentRepository appointmentRepository,
            NotificationService notificationService,
            ApplicationEventPublisher eventPublisher,
            QueueRealtimeService queueRealtimeService,
            AuditLogService auditLogService
    ) {
        this.waitingListRepository = waitingListRepository;
        this.providerRepository = providerRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
        this.queueRealtimeService = queueRealtimeService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public WaitlistResponseDto joinWaitingList(Long customerId, JoinWaitlistRequest request) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        Provider provider = providerRepository.findByIdWithUser(request.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found"));

        if (request.getDesiredDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("Cannot join waiting list for a past date");
        }
        if (provider.getUser().getId().equals(customerId)) {
            throw new BadRequestException("Providers cannot join their own waiting list");
        }

        TimeSlot targetSlot = null;
        if (request.getTimeSlotId() != null) {
            targetSlot = timeSlotRepository.findByIdWithProvider(request.getTimeSlotId())
                    .orElseThrow(() -> new ResourceNotFoundException("Time slot not found"));
            if (!targetSlot.getProvider().getId().equals(provider.getId())) {
                throw new BadRequestException("Time slot does not belong to the selected provider");
            }
            if (targetSlot.getStatus() == SlotStatus.AVAILABLE
                    && targetSlot.getBookedCount() < targetSlot.getMaxCapacity()) {
                throw new ConflictException("This slot currently has open seats—please book it directly!");
            }
        }

        boolean alreadyWaiting = waitingListRepository.existsByCustomerIdAndProviderIdAndDesiredDateAndStatusIn(
                customerId,
                provider.getId(),
                request.getDesiredDate(),
                ACTIVE_WAITLIST
        );
        if (alreadyWaiting) {
            throw new ConflictException("You are already on the waiting list for this provider on " + request.getDesiredDate());
        }

        WaitingList entry = new WaitingList();
        entry.setCustomer(customer);
        entry.setProvider(provider);
        entry.setTimeSlot(targetSlot);
        entry.setDesiredDate(request.getDesiredDate());
        entry.setPriorityOrder(0);
        entry.setStatus(WaitingListStatus.WAITING);

        WaitingList saved = waitingListRepository.save(entry);

        notificationService.sendNotification(
                customer,
                "Added to Smart Waiting List",
                "You joined the waiting list for " + provider.getUser().getFullName()
                        + " on " + request.getDesiredDate() + ". You will receive a timed offer if a slot opens.",
                NotificationType.WAITLIST,
                saved.getId()
        );

        auditLogService.log(
                customer.getId(),
                customer.getEmail(),
                customer.getRole().name(),
                "WAITLIST_JOINED",
                "WAITLIST",
                saved.getId(),
                "WL-" + saved.getId(),
                "Joined waitlist for " + provider.getUser().getFullName() + " on " + request.getDesiredDate()
        );

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<WaitlistResponseDto> getMyWaitlist(Long customerId) {
        return waitingListRepository.findByCustomerIdWithDetails(customerId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<WaitlistResponseDto> getAllWaitlistForAdmin(WaitingListStatus status) {
        return waitingListRepository.findAllWithDetails(status)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public WaitlistResponseDto cancelWaitlistEntry(Long waitlistId, Long customerId) {
        WaitingList entry = waitingListRepository.findByIdWithDetails(waitlistId)
                .orElseThrow(() -> new ResourceNotFoundException("Waiting list entry not found"));

        if (!entry.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You cannot cancel another user's waiting list entry");
        }
        return rejectOrCancelInternal(entry, false);
    }

    @Transactional
    public WaitlistResponseDto rejectWaitlistOffer(Long waitlistId, Long customerId) {
        WaitingList entry = waitingListRepository.findByIdWithDetails(waitlistId)
                .orElseThrow(() -> new ResourceNotFoundException("Waiting list entry not found"));

        if (!entry.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You cannot respond to another user's waiting list offer");
        }
        if (entry.getStatus() != WaitingListStatus.NOTIFIED) {
            throw new ConflictException("No active waitlist offer is pending on this entry");
        }
        return rejectOrCancelInternal(entry, true);
    }

    private WaitlistResponseDto rejectOrCancelInternal(WaitingList entry, boolean isExplicitReject) {
        TimeSlot releasedOfferSlot = entry.getOfferedSlot();
        WaitingListStatus previousStatus = entry.getStatus();

        entry.setStatus(WaitingListStatus.CANCELLED);
        entry.setOfferedSlot(null);
        entry.setOfferExpiresAt(null);
        WaitingList saved = waitingListRepository.save(entry);

        auditLogService.log(
                entry.getCustomer().getId(),
                entry.getCustomer().getEmail(),
                entry.getCustomer().getRole().name(),
                isExplicitReject ? "WAITLIST_REJECTED" : "WAITLIST_CANCELLED",
                "WAITLIST",
                saved.getId(),
                "WL-" + saved.getId(),
                (isExplicitReject ? "Rejected waitlist offer" : "Left waitlist")
                        + " for " + entry.getProvider().getUser().getFullName()
        );

        // Immediately offer released slot to next eligible waiter if this was an active NOTIFIED offer
        if (previousStatus == WaitingListStatus.NOTIFIED
                && releasedOfferSlot != null
                && releasedOfferSlot.getStatus() == SlotStatus.AVAILABLE
                && releasedOfferSlot.getBookedCount() < releasedOfferSlot.getMaxCapacity()) {
            notifyNextEligibleCustomer(releasedOfferSlot);
        }

        return toDto(saved);
    }

    @Transactional
    public AppointmentResponseDto acceptWaitlistOffer(Long waitlistId, Long customerId) {
        WaitingList entry = waitingListRepository.findByIdWithDetails(waitlistId)
                .orElseThrow(() -> new ResourceNotFoundException("Waiting list entry not found"));

        if (!entry.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You cannot claim another customer's waitlist offer");
        }
        if (entry.getStatus() != WaitingListStatus.NOTIFIED) {
            throw new ConflictException("This waitlist entry does not have an active slot offer");
        }

        TimeSlot offered = entry.getOfferedSlot() != null ? entry.getOfferedSlot() : entry.getTimeSlot();
        if (offered == null) {
            throw new BadRequestException("No released slot is attached to this offer");
        }

        LocalDateTime now = LocalDateTime.now();
        if (entry.getOfferExpiresAt() != null && entry.getOfferExpiresAt().isBefore(now)) {
            entry.setStatus(WaitingListStatus.EXPIRED);
            entry.setOfferedSlot(null);
            waitingListRepository.save(entry);
            notifyNextEligibleCustomer(offered);
            throw new ConflictException("Your waitlist offer has expired and was passed to the next customer");
        }

        // Acquire pessimistic write lock so two users can never claim the same slot simultaneously
        TimeSlot lockedSlot = timeSlotRepository.findByIdForUpdate(offered.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Offered time slot not found"));

        if (lockedSlot.getStatus() != SlotStatus.AVAILABLE
                || lockedSlot.getBookedCount() >= lockedSlot.getMaxCapacity()) {
            throw new ConflictException("Sorry, this time slot has already been filled");
        }
        if (lockedSlot.getSlotDate().isBefore(LocalDate.now())
                || (lockedSlot.getSlotDate().equals(LocalDate.now()) && lockedSlot.getEndTime().isBefore(LocalTime.now()))) {
            entry.setStatus(WaitingListStatus.EXPIRED);
            waitingListRepository.save(entry);
            throw new BadRequestException("Offered time slot has already passed");
        }

        User customer = entry.getCustomer();
        Provider provider = lockedSlot.getProvider();

        if (appointmentRepository.existsCustomerTimeOverlap(
                customer.getId(),
                lockedSlot.getSlotDate(),
                lockedSlot.getStartTime(),
                lockedSlot.getEndTime(),
                ACTIVE_APPT_STATUSES
        )) {
            throw new ConflictException("You already have another active appointment overlapping this slot time");
        }

        int nextBooked = lockedSlot.getBookedCount() + 1;
        lockedSlot.setBookedCount(nextBooked);
        if (nextBooked >= lockedSlot.getMaxCapacity()) {
            lockedSlot.setStatus(SlotStatus.FULL);
        }
        timeSlotRepository.save(lockedSlot);

        int maxToken = appointmentRepository.findMaxTokenNumberForProviderAndDate(
                provider.getId(), lockedSlot.getSlotDate()
        );

        Appointment appt = new Appointment();
        appt.setBookingReference(generateUniqueReference(lockedSlot.getSlotDate()));
        appt.setQrToken(generateUniqueQrToken());
        appt.setCustomer(customer);
        appt.setProvider(provider);
        appt.setTimeSlot(lockedSlot);
        appt.setTokenNumber(maxToken + 1);
        appt.setStatus(AppointmentStatus.BOOKED);
        appt.setReason("Waitlist Reallocation");
        Appointment savedAppt = appointmentRepository.save(appt);

        entry.setStatus(WaitingListStatus.BOOKED);
        entry.setTimeSlot(lockedSlot);
        waitingListRepository.save(entry);

        String tokenCode = AppointmentService.formatTokenCode(savedAppt.getTokenNumber());
        notificationService.sendNotification(
                customer,
                "Waitlist Slot Confirmed (" + savedAppt.getBookingReference() + ")",
                "You accepted the waitlist offer with " + provider.getUser().getFullName()
                        + " on " + lockedSlot.getSlotDate() + " (" + lockedSlot.getStartTime() + "). Token " + tokenCode,
                NotificationType.BOOKING,
                savedAppt.getId()
        );

        eventPublisher.publishEvent(new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.BOOKING,
                savedAppt.getId(),
                savedAppt.getBookingReference(),
                customer.getFullName(),
                customer.getPhone(),
                provider.getUser().getFullName(),
                lockedSlot.getSlotDate(),
                lockedSlot.getStartTime(),
                customer.getEmail(),
                savedAppt.getTokenNumber()
        ));

        auditLogService.log(
                customer.getId(),
                customer.getEmail(),
                customer.getRole().name(),
                "WAITLIST_ACCEPTED",
                "APPOINTMENT",
                savedAppt.getId(),
                savedAppt.getBookingReference(),
                "Claimed waitlist offer for slot #" + lockedSlot.getId()
        );

        queueRealtimeService.publishQueueChanged(provider.getId(), lockedSlot.getSlotDate(), "WAITLIST_ACCEPTED");
        return toAppointmentDto(savedAppt);
    }

    @Transactional
    public void notifyNextEligibleCustomer(TimeSlot freedSlot) {
        if (freedSlot == null) return;
        LocalDateTime now = LocalDateTime.now();

        // Prevent offering the same released slot to two waitlist customers simultaneously
        if (waitingListRepository.existsActiveOfferForSlot(freedSlot.getId(), now)) {
            return;
        }

        List<WaitingList> eligible = waitingListRepository.findNextEligibleWaiters(
                freedSlot.getProvider().getId(),
                freedSlot.getSlotDate(),
                freedSlot.getId()
        );

        if (eligible.isEmpty()) {
            return;
        }

        long ttl = offerExpiryMinutes > 0 ? offerExpiryMinutes : 10;
        WaitingList next = eligible.get(0);
        next.setStatus(WaitingListStatus.NOTIFIED);
        next.setNotifiedAt(now);
        next.setOfferedAt(now);
        next.setOfferExpiresAt(now.plusMinutes(ttl));
        next.setOfferedSlot(freedSlot);
        if (next.getTimeSlot() == null) {
            next.setTimeSlot(freedSlot);
        }
        WaitingList saved = waitingListRepository.save(next);

        String providerName = freedSlot.getProvider().getUser().getFullName();
        notificationService.sendNotification(
                next.getCustomer(),
                "Waitlist Offer! Claim Within " + ttl + " Mins",
                "A slot with " + providerName + " on " + freedSlot.getSlotDate()
                        + " (" + freedSlot.getStartTime() + " - " + freedSlot.getEndTime()
                        + ") opened up! Open Notifications & Waitlist to Accept or Reject before "
                        + saved.getOfferExpiresAt().toLocalTime().toString().substring(0, 5) + ".",
                NotificationType.WAITLIST,
                saved.getId()
        );

        eventPublisher.publishEvent(new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.WAITLIST_OFFER,
                saved.getId(),
                "WL-" + saved.getId(),
                next.getCustomer().getFullName(),
                next.getCustomer().getPhone(),
                providerName,
                freedSlot.getSlotDate(),
                freedSlot.getStartTime(),
                next.getCustomer().getEmail(),
                null
        ));

        auditLogService.logSystem(
                "WAITLIST_OFFERED",
                "WAITLIST",
                saved.getId(),
                "WL-" + saved.getId(),
                "Offered freed slot #" + freedSlot.getId() + " to " + next.getCustomer().getEmail()
                        + " (expires in " + ttl + "m)"
        );
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void expireAndReallocateOffers() {
        LocalDateTime now = LocalDateTime.now();
        List<WaitingList> expired = waitingListRepository.findExpiredOffers(now);
        for (WaitingList entry : expired) {
            TimeSlot freedSlot = entry.getOfferedSlot();
            entry.setStatus(WaitingListStatus.EXPIRED);
            entry.setOfferedSlot(null);
            waitingListRepository.save(entry);

            notificationService.sendNotification(
                    entry.getCustomer(),
                    "Waitlist Offer Expired",
                    "Your timed waitlist offer for " + entry.getProvider().getUser().getFullName()
                            + " on " + entry.getDesiredDate() + " has expired.",
                    NotificationType.WAITLIST,
                    entry.getId()
            );

            auditLogService.logSystem(
                    "WAITLIST_EXPIRED",
                    "WAITLIST",
                    entry.getId(),
                    "WL-" + entry.getId(),
                    "Timed offer expired for " + entry.getCustomer().getEmail()
            );

            if (freedSlot != null
                    && freedSlot.getStatus() == SlotStatus.AVAILABLE
                    && freedSlot.getBookedCount() < freedSlot.getMaxCapacity()) {
                notifyNextEligibleCustomer(freedSlot);
            }
        }
    }

    @Transactional
    public void adminCancelWaitlist(Long waitlistId) {
        WaitingList entry = waitingListRepository.findByIdWithDetails(waitlistId)
                .orElseThrow(() -> new ResourceNotFoundException("Waitlist entry not found"));
        rejectOrCancelInternal(entry, false);
    }

    @Transactional
    public void markWaitlistBookedIfPresent(Long customerId, Long providerId, LocalDate slotDate) {
        List<WaitingList> matches = waitingListRepository.findByCustomerIdAndProviderIdAndDesiredDateAndStatusIn(
                customerId, providerId, slotDate, ACTIVE_WAITLIST
        );
        for (WaitingList entry : matches) {
            entry.setStatus(WaitingListStatus.BOOKED);
        }
        if (!matches.isEmpty()) {
            waitingListRepository.saveAll(matches);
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

    private WaitlistResponseDto toDto(WaitingList w) {
        WaitlistResponseDto dto = new WaitlistResponseDto();
        dto.setId(w.getId());
        if (w.getCustomer() != null) {
            dto.setCustomerId(w.getCustomer().getId());
            dto.setCustomerName(w.getCustomer().getFullName());
            dto.setCustomerEmail(w.getCustomer().getEmail());
        }
        dto.setProviderId(w.getProvider().getId());
        dto.setProviderName(w.getProvider().getUser().getFullName());
        dto.setSpecialization(w.getProvider().getSpecialization());
        if (w.getTimeSlot() != null) {
            dto.setTimeSlotId(w.getTimeSlot().getId());
            dto.setSlotStartTime(w.getTimeSlot().getStartTime());
            dto.setSlotEndTime(w.getTimeSlot().getEndTime());
        }
        if (w.getOfferedSlot() != null) {
            dto.setOfferedSlotId(w.getOfferedSlot().getId());
            dto.setOfferedStartTime(w.getOfferedSlot().getStartTime());
            dto.setOfferedEndTime(w.getOfferedSlot().getEndTime());
        }
        dto.setDesiredDate(w.getDesiredDate());
        dto.setStatus(w.getStatus());
        dto.setNotifiedAt(w.getNotifiedAt());
        dto.setOfferExpiresAt(w.getOfferExpiresAt());
        if (w.getStatus() == WaitingListStatus.NOTIFIED && w.getOfferExpiresAt() != null) {
            long secs = Duration.between(LocalDateTime.now(), w.getOfferExpiresAt()).getSeconds();
            dto.setOfferRemainingSeconds(Math.max(0, secs));
        }
        if (w.getStatus() == WaitingListStatus.WAITING || w.getStatus() == WaitingListStatus.NOTIFIED) {
            List<WaitingList> queue = waitingListRepository.findActiveQueueForProviderAndDate(
                    w.getProvider().getId(), w.getDesiredDate()
            );
            for (int i = 0; i < queue.size(); i++) {
                if (queue.get(i).getId().equals(w.getId())) {
                    dto.setQueuePosition(i + 1);
                    break;
                }
            }
        }
        dto.setCreatedAt(w.getCreatedAt());
        return dto;
    }

    private AppointmentResponseDto toAppointmentDto(Appointment a) {
        AppointmentResponseDto dto = new AppointmentResponseDto();
        dto.setId(a.getId());
        dto.setBookingReference(a.getBookingReference());
        dto.setTokenNumber(a.getTokenNumber());
        dto.setTokenCode(AppointmentService.formatTokenCode(a.getTokenNumber()));
        dto.setQrToken(a.getQrToken());
        dto.setQrCodePayload(a.getQrToken() != null ? "T9QR:" + a.getQrToken() : null);
        dto.setStatus(a.getStatus());
        dto.setReason(a.getReason());
        dto.setCustomerId(a.getCustomer().getId());
        dto.setCustomerName(a.getCustomer().getFullName());
        dto.setCustomerEmail(a.getCustomer().getEmail());
        dto.setProviderId(a.getProvider().getId());
        dto.setProviderName(a.getProvider().getUser().getFullName());
        dto.setSpecialization(a.getProvider().getSpecialization());
        dto.setClinicOrLocation(a.getProvider().getClinicOrLocation());
        dto.setTimeSlotId(a.getTimeSlot().getId());
        dto.setSlotDate(a.getTimeSlot().getSlotDate());
        dto.setStartTime(a.getTimeSlot().getStartTime());
        dto.setEndTime(a.getTimeSlot().getEndTime());
        dto.setCreatedAt(a.getCreatedAt());
        return dto;
    }
}
