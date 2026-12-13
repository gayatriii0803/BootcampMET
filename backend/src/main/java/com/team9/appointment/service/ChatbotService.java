package com.team9.appointment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team9.appointment.dto.appointment.AppointmentResponseDto;
import com.team9.appointment.dto.appointment.CreateAppointmentRequest;
import com.team9.appointment.dto.chatbot.ChatbotConfirmRequest;
import com.team9.appointment.dto.chatbot.ChatbotResponseDto;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.dto.queue.CustomerQueueTrackingDto;
import com.team9.appointment.dto.slot.SlotRecommendationDto;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.security.CustomUserDetails;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Built-in rule-based backend assistant & voice NLP command parser.
 * Connects directly to real provider, slot, appointment, and queue APIs,
 * scoped strictly to the authenticated user, and enforces explicit confirmation
 * before creating, rescheduling, or cancelling any appointment.
 */
@Service
public class ChatbotService {

    private static final Logger log = LoggerFactory.getLogger(ChatbotService.class);

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("\\b(20\\d{2}-\\d{2}-\\d{2})\\b");
    private static final Pattern TIME_AMPM_PATTERN = Pattern.compile("\\b(1[0-2]|0?[1-9])(?::([0-5]\\d))?\\s*(am|pm)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME_24H_PATTERN = Pattern.compile("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b");
    private static final Pattern AFTER_TIME_PATTERN = Pattern.compile("\\bafter\\s+((?:1[0-2]|0?[1-9])(?::[0-5]\\d)?\\s*(?:am|pm)|(?:[01]?\\d|2[0-3]):[0-5]\\d)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern BEFORE_TIME_PATTERN = Pattern.compile("\\bbefore\\s+((?:1[0-2]|0?[1-9])(?::[0-5]\\d)?\\s*(?:am|pm)|(?:[01]?\\d|2[0-3]):[0-5]\\d)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern BOOKING_REF_PATTERN = Pattern.compile("\\b(T9-[A-Z0-9-]+)\\b", Pattern.CASE_INSENSITIVE);

    private static final List<AppointmentStatus> ACTIVE_STATUSES = List.of(
            AppointmentStatus.BOOKED,
            AppointmentStatus.CHECKED_IN,
            AppointmentStatus.WAITING,
            AppointmentStatus.SERVING,
            AppointmentStatus.IN_PROGRESS
    );

    private final ProviderService providerService;
    private final RecommendationService recommendationService;
    private final AppointmentService appointmentService;
    private final QueueService queueService;
    private final AuditLogService auditLogService;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.ai.api-key:}")
    private String aiApiKey = "";

    @Value("${app.ai.api-url:https://api.openai.com/v1/chat/completions}")
    private String aiApiUrl = "https://api.openai.com/v1/chat/completions";

    @Value("${app.ai.model:gpt-4o-mini}")
    private String aiModel = "gpt-4o-mini";

    public ChatbotService(
            ProviderService providerService,
            RecommendationService recommendationService,
            AppointmentService appointmentService,
            QueueService queueService,
            AuditLogService auditLogService
    ) {
        this.providerService = providerService;
        this.recommendationService = recommendationService;
        this.appointmentService = appointmentService;
        this.queueService = queueService;
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    void configureAiSettings(
            @Value("${app.ai.api-key:}") String aiApiKey,
            @Value("${app.ai.api-url:https://api.openai.com/v1/chat/completions}") String aiApiUrl,
            @Value("${app.ai.model:gpt-4o-mini}") String aiModel
    ) {
        this.aiApiKey = aiApiKey != null ? aiApiKey.trim() : "";
        this.aiApiUrl = aiApiUrl != null ? aiApiUrl.trim() : "https://api.openai.com/v1/chat/completions";
        this.aiModel = aiModel != null ? aiModel.trim() : "gpt-4o-mini";
    }

    @Transactional(readOnly = true)
    public ChatbotResponseDto processMessage(String rawMessage, String inputMode, CustomUserDetails actor) {
        if (actor == null) {
            throw new AccessDeniedException("Authentication is required to use the assistant");
        }
        String text = rawMessage != null ? rawMessage.trim() : "";
        if (text.isEmpty()) {
            throw new BadRequestException("Message cannot be empty");
        }

        String lower = text.toLowerCase(Locale.ROOT);
        List<ProviderResponseDto> allProviders = providerService.searchProviders(null, null, false);
        ChatbotResponseDto.ParsedEntities entities = extractEntities(text, lower, allProviders);
        String intent = detectIntent(lower, entities);

        ChatbotResponseDto resp = new ChatbotResponseDto();
        resp.setDetectedIntent(intent);
        resp.setParsedEntities(entities);

        switch (intent) {
            case "GREETING", "HELP" -> {
                resp.setReply(
                        "Hello! I am the QueueFlow Appointment Desk. I can help you:\n"
                                + "• Find available doctors & specialists (e.g., \"Find cardiologist tomorrow\")\n"
                                + "• Check or book slots (e.g., \"Book an appointment with Dr. Sharma tomorrow at 11 AM\")\n"
                                + "• Track your live queue & estimated waiting time (\"What is my queue position?\")\n"
                                + "• Reschedule or cancel upcoming appointments (always with your confirmation)."
                );
            }
            case "FAQ" -> resp.setReply(buildFaqReply(lower));
            case "QUEUE_STATUS" -> handleQueueStatus(actor, resp);
            case "MY_APPOINTMENTS" -> handleMyAppointments(actor, resp);
            case "CANCEL_APPOINTMENT" -> handleCancelIntent(actor, entities, resp);
            case "RESCHEDULE_APPOINTMENT" -> handleRescheduleIntent(actor, entities, resp);
            case "BOOK_APPOINTMENT", "CHECK_AVAILABILITY" -> handleSlotLookupOrBooking(actor, entities, "BOOK_APPOINTMENT".equals(intent), inputMode, resp);
            case "FIND_PROVIDERS" -> handleFindProviders(entities, allProviders, resp);
            default -> {
                resp.setDetectedIntent("FALLBACK");
                resp.setReply(
                        "I couldn't map that to a specific action yet. Try asking things like:\n"
                                + "• \"Book an appointment with Dr. Sharma tomorrow at 11 AM\"\n"
                                + "• \"Find available providers\"\n"
                                + "• \"Check my queue position and wait time\"\n"
                                + "• \"Cancel my appointment\""
                );
            }
        }

        if (aiApiKey != null && !aiApiKey.isBlank() && resp.getReply() != null) {
            tryAiPhasedRefinement(text, resp);
        }
        resp.setSpokenReply(buildSpokenReply(resp.getReply()));
        return resp;
    }

    @Transactional
    public AppointmentResponseDto executeConfirmedAction(ChatbotConfirmRequest request, CustomUserDetails actor) {
        if (actor == null) {
            throw new AccessDeniedException("Authentication required");
        }
        String action = request.getActionType() != null ? request.getActionType().trim().toUpperCase(Locale.ROOT) : "";
        return switch (action) {
            case "BOOK" -> {
                if (actor.getRole() != Role.CUSTOMER) {
                    throw new BadRequestException("Only CUSTOMER accounts can create bookings via assistant");
                }
                if (request.getSlotId() == null) {
                    throw new BadRequestException("Slot ID is required to confirm booking");
                }
                CreateAppointmentRequest createReq = new CreateAppointmentRequest();
                createReq.setTimeSlotId(request.getSlotId());
                createReq.setReason(
                        request.getReason() != null && !request.getReason().isBlank()
                                ? request.getReason().trim()
                                : "Booked via Smart Assistant"
                );
                AppointmentResponseDto booked = appointmentService.bookAppointment(actor.getId(), createReq);
                if (auditLogService != null) {
                    auditLogService.log(actor, "CHATBOT_BOOKING_CONFIRMED", "APPOINTMENT",
                            booked.getId(), booked.getBookingReference(), "Confirmed booking via AI/Voice assistant");
                }
                yield booked;
            }
            case "CANCEL" -> {
                if (request.getAppointmentId() == null) {
                    throw new BadRequestException("Appointment ID is required to cancel");
                }
                AppointmentResponseDto cancelled = appointmentService.cancelAppointment(request.getAppointmentId(), actor);
                if (auditLogService != null) {
                    auditLogService.log(actor, "CHATBOT_CANCEL_CONFIRMED", "APPOINTMENT",
                            cancelled.getId(), cancelled.getBookingReference(), "Confirmed cancellation via AI/Voice assistant");
                }
                yield cancelled;
            }
            case "RESCHEDULE" -> {
                if (request.getAppointmentId() == null || request.getNewTimeSlotId() == null) {
                    throw new BadRequestException("Both appointment ID and new slot ID are required to reschedule");
                }
                AppointmentResponseDto rescheduled = appointmentService.rescheduleAppointment(
                        request.getAppointmentId(), request.getNewTimeSlotId(), actor);
                if (auditLogService != null) {
                    auditLogService.log(actor, "CHATBOT_RESCHEDULE_CONFIRMED", "APPOINTMENT",
                            rescheduled.getId(), rescheduled.getBookingReference(), "Confirmed reschedule via AI/Voice assistant");
                }
                yield rescheduled;
            }
            default -> throw new BadRequestException("Unsupported confirmation action: " + action);
        };
    }

    private void handleQueueStatus(CustomUserDetails actor, ChatbotResponseDto resp) {
        if (actor.getRole() != Role.CUSTOMER) {
            resp.setReply("Queue tracking is personalized for CUSTOMER bookings. Open Queue Management on your portal to inspect live queues.");
            return;
        }
        List<CustomerQueueTrackingDto> tracking = queueService.getCustomerQueueTracking(actor.getId());
        resp.setQueueStatuses(tracking);
        if (tracking.isEmpty()) {
            resp.setReply("You currently have no active appointments in today's or upcoming queues.");
            return;
        }
        CustomerQueueTrackingDto top = tracking.get(0);
        StringBuilder sb = new StringBuilder("Here is your live queue status:\n");
        sb.append("• Token: ").append(top.getTokenCode())
                .append(" with ").append(top.getProviderName())
                .append(" (").append(top.getStatus()).append(")\n");
        if (top.getCurrentlyServingTokenCode() != null) {
            sb.append("• Currently Serving: ").append(top.getCurrentlyServingTokenCode()).append("\n");
        }
        sb.append("• Queue Position: #").append(top.getQueuePosition() != null ? top.getQueuePosition() : 1)
                .append(" (People Ahead: ").append(top.getPeopleAhead() != null ? top.getPeopleAhead() : 0).append(")\n");
        sb.append("• Estimated Wait Time: ").append(top.getEstimatedWaitMinutes()).append(" minutes.");
        resp.setReply(sb.toString());
    }

    private void handleMyAppointments(CustomUserDetails actor, ChatbotResponseDto resp) {
        if (actor.getRole() != Role.CUSTOMER) {
            resp.setReply("Personal bookings view applies to CUSTOMER accounts.");
            return;
        }
        List<AppointmentResponseDto> active = appointmentService.getMyAppointments(actor.getId(), null)
                .stream()
                .filter(a -> ACTIVE_STATUSES.contains(a.getStatus()))
                .toList();
        resp.setAppointments(active);
        if (active.isEmpty()) {
            resp.setReply("You do not have any upcoming active appointments right now.");
            return;
        }
        StringBuilder sb = new StringBuilder("You have ").append(active.size()).append(" active appointment(s):\n");
        for (int i = 0; i < Math.min(3, active.size()); i++) {
            AppointmentResponseDto a = active.get(i);
            sb.append(i + 1).append(". ").append(a.getBookingReference())
                    .append(" — ").append(a.getProviderName())
                    .append(" on ").append(a.getSlotDate())
                    .append(" at ").append(a.getStartTime().toString().substring(0, 5))
                    .append(" [").append(a.getStatus()).append("]\n");
        }
        resp.setReply(sb.toString().trim());
    }

    private void handleCancelIntent(
            CustomUserDetails actor,
            ChatbotResponseDto.ParsedEntities entities,
            ChatbotResponseDto resp
    ) {
        if (actor.getRole() != Role.CUSTOMER) {
            resp.setReply("Only customer bookings can be cancelled here.");
            return;
        }
        List<AppointmentResponseDto> cancellable = appointmentService.getMyAppointments(actor.getId(), null)
                .stream()
                .filter(a -> ACTIVE_STATUSES.contains(a.getStatus())
                        && a.getStatus() != AppointmentStatus.SERVING
                        && a.getStatus() != AppointmentStatus.IN_PROGRESS)
                .toList();
        if (cancellable.isEmpty()) {
            resp.setReply("You don't have any active appointments available to cancel.");
            return;
        }
        AppointmentResponseDto target = matchAppointment(cancellable, entities);
        resp.setAppointments(List.of(target));

        ChatbotResponseDto.PendingActionDto pending = new ChatbotResponseDto.PendingActionDto();
        pending.setActionType("CANCEL");
        pending.setAppointmentId(target.getId());
        pending.setSummary("Cancel " + target.getBookingReference() + " with " + target.getProviderName()
                + " on " + target.getSlotDate() + " at " + target.getStartTime().toString().substring(0, 5));
        pending.setConfirmationPrompt("Please confirm if you want me to cancel this appointment.");
        resp.setPendingAction(pending);
        resp.setRequiresConfirmation(true);
        resp.setReply("I found appointment " + target.getBookingReference() + " with " + target.getProviderName()
                + " on " + target.getSlotDate() + " at " + target.getStartTime().toString().substring(0, 5)
                + ". Click Confirm below to cancel it.");
    }

    private void handleRescheduleIntent(
            CustomUserDetails actor,
            ChatbotResponseDto.ParsedEntities entities,
            ChatbotResponseDto resp
    ) {
        if (actor.getRole() != Role.CUSTOMER) {
            resp.setReply("Only customer bookings can be rescheduled here.");
            return;
        }
        List<AppointmentResponseDto> reschedulable = appointmentService.getMyAppointments(actor.getId(), null)
                .stream()
                .filter(a -> ACTIVE_STATUSES.contains(a.getStatus()))
                .toList();
        if (reschedulable.isEmpty()) {
            resp.setReply("You don't have any active appointments to reschedule.");
            return;
        }
        AppointmentResponseDto target = matchAppointment(reschedulable, entities);
        List<SlotRecommendationDto> openSlots = recommendationService.getRecommendations(
                entities.getDate(),
                entities.getTime(),
                target.getDepartmentOrCategory(),
                target.getProviderId(),
                4
        ).stream().filter(s -> !s.getSlotId().equals(target.getTimeSlotId())).toList();

        resp.setAppointments(List.of(target));
        resp.setSlots(openSlots);

        if (openSlots.isEmpty()) {
            resp.setReply("I found your appointment " + target.getBookingReference()
                    + ", but no alternative open slots matched right now. Try specifying another date or provider.");
            return;
        }

        SlotRecommendationDto best = openSlots.get(0);
        ChatbotResponseDto.PendingActionDto pending = new ChatbotResponseDto.PendingActionDto();
        pending.setActionType("RESCHEDULE");
        pending.setAppointmentId(target.getId());
        pending.setNewTimeSlotId(best.getSlotId());
        pending.setSummary("Move " + target.getBookingReference() + " to " + best.getProviderName()
                + " on " + best.getSlotDate() + " at " + best.getStartTime().toString().substring(0, 5));
        pending.setConfirmationPrompt("Confirm rescheduling to this new slot?");
        resp.setPendingAction(pending);
        resp.setRequiresConfirmation(true);
        resp.setReply("I found " + openSlots.size() + " alternative slot(s) for " + target.getBookingReference()
                + ". The top option is " + best.getProviderName() + " on " + best.getSlotDate()
                + " at " + best.getStartTime().toString().substring(0, 5) + ". Confirm below or pick another slot.");
    }

    private void handleSlotLookupOrBooking(
            CustomUserDetails actor,
            ChatbotResponseDto.ParsedEntities entities,
            boolean isBookingIntent,
            String inputMode,
            ChatbotResponseDto resp
    ) {
        LocalDate targetDate = entities.getDate() != null ? entities.getDate() : LocalDate.now();
        int fetchLimit = (entities.getAfterTime() != null
                || entities.getBeforeTime() != null
                || entities.isPreferLowWait()) ? 12 : 5;
        List<SlotRecommendationDto> rawMatches = recommendationService.getRecommendations(
                targetDate,
                entities.getTime(),
                entities.getDepartment(),
                entities.getProviderId(),
                fetchLimit
        );
        List<SlotRecommendationDto> matches = rawMatches.stream()
                .filter(s -> entities.getAfterTime() == null
                        || (s.getStartTime() != null && !s.getStartTime().isBefore(entities.getAfterTime())))
                .filter(s -> entities.getBeforeTime() == null
                        || (s.getStartTime() != null && !s.getStartTime().isAfter(entities.getBeforeTime())))
                .sorted(entities.isPreferLowWait()
                        ? Comparator.comparingInt((SlotRecommendationDto s) -> crowdLevelRank(s.getCrowdLevel()))
                                .thenComparingInt(SlotRecommendationDto::getAvgServiceMinutes)
                                .thenComparing(Comparator.comparingInt(SlotRecommendationDto::getRemainingCapacity).reversed())
                                .thenComparing(SlotRecommendationDto::getSlotDate)
                                .thenComparing(SlotRecommendationDto::getStartTime)
                        : Comparator.comparingInt(SlotRecommendationDto::getScore).reversed())
                .limit(5)
                .toList();
        resp.setSlots(matches);

        if (matches.isEmpty()) {
            resp.setReply("I couldn't find any open appointment slots matching your criteria within the next 14 days. "
                    + "Try another date, specialty, or join the Smart Waiting List on a provider's calendar page.");
            return;
        }

        SlotRecommendationDto best = matches.get(0);
        if (isBookingIntent && actor.getRole() == Role.CUSTOMER) {
            ChatbotResponseDto.PendingActionDto pending = new ChatbotResponseDto.PendingActionDto();
            pending.setActionType("BOOK");
            pending.setSlotId(best.getSlotId());
            pending.setSummary("Book with " + best.getProviderName() + " (" + best.getSpecialization() + ") on "
                    + best.getSlotDate() + " at " + best.getStartTime().toString().substring(0, 5));
            pending.setConfirmationPrompt(
                    "VOICE".equalsIgnoreCase(inputMode)
                            ? "Voice command matched! Please confirm before booking."
                            : "Please confirm to book this slot."
            );
            resp.setPendingAction(pending);
            resp.setRequiresConfirmation(true);
            resp.setReply("I found " + matches.size() + " available slot(s). Best match: "
                    + best.getProviderName() + " on " + best.getSlotDate()
                    + " at " + best.getStartTime().toString().substring(0, 5)
                    + (best.getExplanation() != null ? " (" + best.getExplanation() + ")" : "")
                    + ". Review details and click Confirm Booking to finalize.");
        } else {
            StringBuilder sb = new StringBuilder("I found ").append(matches.size()).append(" suitable option(s):\n");
            for (int i = 0; i < Math.min(3, matches.size()); i++) {
                SlotRecommendationDto s = matches.get(i);
                sb.append(i + 1).append(". ").append(s.getProviderName())
                        .append(" (").append(s.getSpecialization()).append(") — ")
                        .append(s.getSlotDate()).append(" at ").append(s.getStartTime().toString().substring(0, 5))
                        .append(" [").append(s.getExplanation()).append("]\n");
            }
            resp.setReply(sb.toString().trim());
        }
    }

    private void handleFindProviders(
            ChatbotResponseDto.ParsedEntities entities,
            List<ProviderResponseDto> allProviders,
            ChatbotResponseDto resp
    ) {
        List<ProviderResponseDto> filtered = allProviders.stream()
                .filter(p -> Boolean.TRUE.equals(p.getIsAvailable()))
                .filter(p -> entities.getProviderId() == null || p.getId().equals(entities.getProviderId()))
                .filter(p -> entities.getDepartment() == null
                        || p.getDepartmentOrCategory().equalsIgnoreCase(entities.getDepartment()))
                .limit(6)
                .toList();

        resp.setProviders(filtered);
        if (filtered.isEmpty()) {
            resp.setReply("No matching available providers were found right now.");
            return;
        }
        StringBuilder sb = new StringBuilder("I found ").append(filtered.size()).append(" available provider(s):\n");
        for (ProviderResponseDto p : filtered) {
            sb.append("• ").append(p.getFullName())
                    .append(" (").append(p.getSpecialization()).append(") — ")
                    .append(p.getAvailableSlotCount()).append(" open slots")
                    .append(p.getReviewCount() > 0 ? " • " + p.getAverageRating() + "★" : "")
                    .append("\n");
        }
        resp.setReply(sb.toString().trim());
    }

    private AppointmentResponseDto matchAppointment(
            List<AppointmentResponseDto> candidates,
            ChatbotResponseDto.ParsedEntities entities
    ) {
        if (entities.getBookingReference() != null) {
            for (AppointmentResponseDto a : candidates) {
                if (a.getBookingReference().equalsIgnoreCase(entities.getBookingReference())) {
                    return a;
                }
            }
        }
        if (entities.getProviderId() != null) {
            for (AppointmentResponseDto a : candidates) {
                if (a.getProviderId().equals(entities.getProviderId())) {
                    return a;
                }
            }
        }
        return candidates.get(0);
    }

    public ChatbotResponseDto.ParsedEntities extractEntities(
            String text,
            String lower,
            List<ProviderResponseDto> providers
    ) {
        ChatbotResponseDto.ParsedEntities e = new ChatbotResponseDto.ParsedEntities();

        Matcher refMatcher = BOOKING_REF_PATTERN.matcher(text);
        if (refMatcher.find()) {
            e.setBookingReference(refMatcher.group(1).toUpperCase(Locale.ROOT));
        }

        // Match provider by full name or surname/distinct token
        for (ProviderResponseDto p : providers) {
            String fullLower = p.getFullName().toLowerCase(Locale.ROOT);
            if (lower.contains(fullLower)) {
                e.setProviderId(p.getId());
                e.setProviderName(p.getFullName());
                break;
            }
            String[] parts = fullLower.replace("dr.", "").trim().split("\\s+");
            for (String part : parts) {
                if (part.length() >= 3 && Pattern.compile("\\b" + Pattern.quote(part) + "\\b").matcher(lower).find()) {
                    e.setProviderId(p.getId());
                    e.setProviderName(p.getFullName());
                    break;
                }
            }
            if (e.getProviderId() != null) break;
        }

        // Match department/specialty
        for (ProviderResponseDto p : providers) {
            if (lower.contains(p.getDepartmentOrCategory().toLowerCase(Locale.ROOT))
                    || lower.contains(p.getSpecialization().toLowerCase(Locale.ROOT))) {
                e.setDepartment(p.getDepartmentOrCategory());
                break;
            }
        }
        if (e.getDepartment() == null) {
            if (lower.contains("cardio") || lower.contains("heart")) e.setDepartment("Cardiology");
            else if (lower.contains("dent")) e.setDepartment("Dental");
            else if (lower.contains("derma") || lower.contains("skin")) e.setDepartment("Dermatology");
            else if (lower.contains("ortho") || lower.contains("bone")) e.setDepartment("Orthopedics");
        }

        e.setDate(parseDate(lower));
        e.setTime(parseTime(lower));

        Matcher afterM = AFTER_TIME_PATTERN.matcher(lower);
        if (afterM.find()) {
            LocalTime at = parseTime(afterM.group(1));
            e.setAfterTime(at);
            if (e.getTime() == null) e.setTime(at);
        }
        Matcher beforeM = BEFORE_TIME_PATTERN.matcher(lower);
        if (beforeM.find()) {
            e.setBeforeTime(parseTime(beforeM.group(1)));
        }
        e.setPreferLowWait(
                lower.contains("least wait") || lower.contains("lowest wait")
                        || lower.contains("less crowd") || lower.contains("least crowd")
                        || lower.contains("shortest wait") || lower.contains("least busy")
        );
        return e;
    }

    private LocalDate parseDate(String lower) {
        Matcher iso = ISO_DATE_PATTERN.matcher(lower);
        if (iso.find()) {
            try {
                return LocalDate.parse(iso.group(1));
            } catch (Exception ignored) {
                // fallback below
            }
        }
        LocalDate today = LocalDate.now();
        if (lower.contains("day after tomorrow")) return today.plusDays(2);
        if (lower.contains("tomorrow")) return today.plusDays(1);
        if (lower.contains("today") || lower.contains("tonight")) return today;

        for (DayOfWeek dow : DayOfWeek.values()) {
            if (lower.contains(dow.name().toLowerCase(Locale.ROOT))) {
                return today.with(TemporalAdjusters.nextOrSame(dow));
            }
        }
        return null;
    }

    private LocalTime parseTime(String lower) {
        Matcher ampm = TIME_AMPM_PATTERN.matcher(lower);
        if (ampm.find()) {
            int hour = Integer.parseInt(ampm.group(1));
            int minute = ampm.group(2) != null ? Integer.parseInt(ampm.group(2)) : 0;
            String meridiem = ampm.group(3).toLowerCase(Locale.ROOT);
            if ("pm".equals(meridiem) && hour < 12) hour += 12;
            if ("am".equals(meridiem) && hour == 12) hour = 0;
            return LocalTime.of(hour, minute);
        }
        Matcher h24 = TIME_24H_PATTERN.matcher(lower);
        if (h24.find()) {
            return LocalTime.of(Integer.parseInt(h24.group(1)), Integer.parseInt(h24.group(2)));
        }
        if (lower.contains("morning")) return LocalTime.of(10, 0);
        if (lower.contains("afternoon")) return LocalTime.of(14, 0);
        if (lower.contains("evening")) return LocalTime.of(17, 0);
        return null;
    }

    private String detectIntent(String lower, ChatbotResponseDto.ParsedEntities entities) {
        if (lower.matches("^(hi|hello|hey|good morning|good afternoon|good evening).*")
                || lower.contains("help") || lower.contains("what can you do")) {
            return "HELP";
        }
        if (lower.contains("how does") || lower.contains("waitlist") || lower.contains("qr") && lower.contains("work")) {
            return "FAQ";
        }
        if (lower.contains("cancel")) {
            return "CANCEL_APPOINTMENT";
        }
        if (lower.contains("reschedule") || lower.contains("move my appointment") || lower.contains("postpone")) {
            return "RESCHEDULE_APPOINTMENT";
        }
        if ((lower.contains("queue") || lower.contains("position") || lower.contains("people ahead")
                || lower.contains("my turn") || lower.contains("wait time") || lower.contains("waiting time"))
                && !entities.isPreferLowWait()
                && !lower.contains("need an appointment")
                && !lower.contains("book")
                && entities.getDate() == null) {
            return "QUEUE_STATUS";
        }
        if (lower.contains("my appointment") || lower.contains("my booking") || lower.contains("upcoming")) {
            return "MY_APPOINTMENTS";
        }
        if (lower.contains("book") || lower.contains("schedule appointment") || lower.contains("reserve")) {
            return "BOOK_APPOINTMENT";
        }
        if (lower.contains("earliest") || lower.contains("slot") || lower.contains("available")
                || entities.getDate() != null || entities.getTime() != null) {
            return "CHECK_AVAILABILITY";
        }
        if (lower.contains("find") || lower.contains("doctor") || lower.contains("provider")
                || lower.contains("specialist") || entities.getProviderId() != null || entities.getDepartment() != null) {
            return "FIND_PROVIDERS";
        }
        return "FALLBACK";
    }

    private String buildFaqReply(String lower) {
        if (lower.contains("waitlist")) {
            return "Smart Waiting List: When all slots are full, join the waitlist on a provider's calendar page. "
                    + "If another patient cancels, the next eligible customer receives an exclusive 10-minute offer via SMS, Email, and Notifications to Accept or Decline.";
        }
        if (lower.contains("qr")) {
            return "QR Check-In: Every confirmed booking gets a secure QR Pass (downloadable as PNG or PDF Receipt). "
                    + "When you arrive at the clinic, the provider scans your QR pass to instantly mark you CHECKED_IN and add you to the live queue.";
        }
        return "QueueFlow connects real-time provider calendars, smart waiting list reallocation, live queue ETA prediction, QR check-in passes, and downloadable PDF receipts.";
    }

    private void tryAiPhasedRefinement(String userMessage, ChatbotResponseDto resp) {
        try {
            // Send only non-sensitive intent facts + slot/provider options (never credentials or other users' PII)
            String systemPrompt = "You are QueueFlow Concierge. Rephrase the factual response clearly and concisely "
                    + "using ONLY the facts given in BaseFacts. Never invent times, names, or policies.";
            String baseFacts = resp.getReply();
            Map<String, Object> body = Map.of(
                    "model", aiModel,
                    "temperature", 0.2,
                    "max_tokens", 180,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", "UserQuery: " + userMessage + "\nBaseFacts:\n" + baseFacts)
                    )
            );
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(aiApiUrl))
                    .header("Authorization", "Bearer " + aiApiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(6))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> httpRes = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (httpRes.statusCode() >= 200 && httpRes.statusCode() < 300) {
                JsonNode root = objectMapper.readTree(httpRes.body());
                String content = root.path("choices").path(0).path("message").path("content").asText("").trim();
                if (!content.isEmpty()) {
                    resp.setReply(content);
                    resp.setAiEnhanced(true);
                }
            }
        } catch (Exception ex) {
            log.debug("External AI refinement unavailable, using built-in response: {}", ex.getMessage());
        }
    }

    private int crowdLevelRank(String crowdLevel) {
        if (crowdLevel == null) return 1;
        return switch (crowdLevel.toUpperCase(Locale.ROOT)) {
            case "LOW" -> 0;
            case "MODERATE", "MEDIUM" -> 1;
            default -> 2;
        };
    }

    private String buildSpokenReply(String reply) {
        if (reply == null) return "";
        return reply.replace("•", "")
                .replaceAll("\\s*\\n+\\s*", ". ")
                .replaceAll("\\.\\.", ".")
                .trim();
    }
}
