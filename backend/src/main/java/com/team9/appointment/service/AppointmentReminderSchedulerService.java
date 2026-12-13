package com.team9.appointment.service;

import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.NotificationRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Automated scheduled reminder dispatcher sending 24-hour and 2-hour alerts
 * across in-app notifications, SMS, and Email without sending duplicates.
 */
@Service
public class AppointmentReminderSchedulerService {

    private static final Logger log = LoggerFactory.getLogger(AppointmentReminderSchedulerService.class);

    private final AppointmentRepository appointmentRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final SmsNotificationService smsNotificationService;
    private final EmailNotificationService emailNotificationService;
    private final Set<String> dispatchedStages = ConcurrentHashMap.newKeySet();

    public AppointmentReminderSchedulerService(
            AppointmentRepository appointmentRepository,
            NotificationRepository notificationRepository,
            NotificationService notificationService,
            SmsNotificationService smsNotificationService,
            EmailNotificationService emailNotificationService
    ) {
        this.appointmentRepository = appointmentRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
        this.smsNotificationService = smsNotificationService;
        this.emailNotificationService = emailNotificationService;
    }

    @Scheduled(fixedRate = 900000)
    @Transactional
    public int dispatchUpcomingReminders() {
        return dispatchUpcomingReminders(LocalDateTime.now());
    }

    @Transactional
    public int dispatchUpcomingReminders(LocalDateTime now) {
        LocalDate fromDate = now.toLocalDate();
        LocalDate toDate = fromDate.plusDays(2);
        List<Appointment> upcoming = appointmentRepository.findUpcomingBookedForReminder(fromDate, toDate);
        if (upcoming == null || upcoming.isEmpty()) {
            return 0;
        }

        int sentCount = 0;
        for (Appointment appt : upcoming) {
            if (appt.getTimeSlot() == null || appt.getCustomer() == null || appt.getProvider() == null) {
                continue;
            }
            if (!Boolean.TRUE.equals(appt.getCustomer().getRemindersEnabled())) {
                continue;
            }
            LocalDateTime startDt = LocalDateTime.of(appt.getTimeSlot().getSlotDate(), appt.getTimeSlot().getStartTime());
            long minutesUntil = Duration.between(now, startDt).toMinutes();
            if (minutesUntil <= 0) {
                continue;
            }

            if (minutesUntil <= 135) { // ~2 hours before (up to 2h 15m window)
                if (sendStageReminder(appt, "2H", "[2-Hour Reminder]", "Your appointment starts in under 2 hours")) {
                    sentCount++;
                }
            } else if (minutesUntil <= 1470) { // ~24 hours before (up to 24h 30m window)
                if (sendStageReminder(appt, "24H", "[24-Hour Reminder]", "Your appointment is scheduled within the next 24 hours")) {
                    sentCount++;
                }
            }
        }
        if (sentCount > 0) {
            log.info("Dispatched {} automated appointment reminder(s)", sentCount);
        }
        return sentCount;
    }

    private boolean sendStageReminder(
            Appointment appt,
            String stageCode,
            String titlePrefix,
            String headline
    ) {
        String stageKey = "REMINDER_" + stageCode + ":" + appt.getId();
        if (!dispatchedStages.add(stageKey)) {
            return false;
        }

        // Extra DB duplicate guard across server restarts
        boolean alreadyInDb = notificationRepository.findByUserIdOrderByCreatedAtDesc(appt.getCustomer().getId())
                .stream()
                .anyMatch(n -> n.getType() == NotificationType.REMINDER
                        && appt.getId().equals(n.getReferenceId())
                        && n.getTitle() != null
                        && n.getTitle().startsWith(titlePrefix));
        if (alreadyInDb) {
            return false;
        }

        String tokenCode = AppointmentService.formatTokenCode(appt.getTokenNumber());
        notificationService.sendNotification(
                appt.getCustomer(),
                titlePrefix + " " + appt.getBookingReference(),
                headline + " with " + appt.getProvider().getUser().getFullName()
                        + " on " + appt.getTimeSlot().getSlotDate()
                        + " at " + appt.getTimeSlot().getStartTime()
                        + " (Token " + tokenCode + ").",
                NotificationType.REMINDER,
                appt.getId()
        );

        AppointmentSmsEvent event = new AppointmentSmsEvent(
                AppointmentSmsEvent.EventType.REMINDER,
                appt.getId(),
                appt.getBookingReference(),
                appt.getCustomer().getFullName(),
                appt.getCustomer().getPhone(),
                appt.getProvider().getUser().getFullName(),
                appt.getTimeSlot().getSlotDate(),
                appt.getTimeSlot().getStartTime(),
                appt.getCustomer().getEmail(),
                appt.getTokenNumber()
        );

        try {
            if (Boolean.TRUE.equals(appt.getCustomer().getSmsNotificationsEnabled())) {
                smsNotificationService.sendAppointmentSmsWithDedupKey(event, stageKey);
            }
        } catch (Exception ex) {
            log.warn("Reminder SMS failure ignored for {}: {}", stageKey, ex.getMessage());
        }
        try {
            if (Boolean.TRUE.equals(appt.getCustomer().getEmailNotificationsEnabled())) {
                emailNotificationService.sendAppointmentEmailWithDedupKey(
                        event,
                        stageKey,
                        titlePrefix + " Appointment Reminder (" + appt.getBookingReference() + ") - QueueFlow"
                );
            }
        } catch (Exception ex) {
            log.warn("Reminder email failure ignored for {}: {}", stageKey, ex.getMessage());
        }
        return true;
    }
}
