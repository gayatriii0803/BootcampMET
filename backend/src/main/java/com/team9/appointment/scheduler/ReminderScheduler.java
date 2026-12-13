package com.team9.appointment.scheduler;

import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.enums.NotificationType;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.NotificationRepository;
import com.team9.appointment.service.NotificationService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ReminderScheduler {

    private final AppointmentRepository appointmentRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private ApplicationEventPublisher eventPublisher;

    public ReminderScheduler(
            AppointmentRepository appointmentRepository,
            NotificationRepository notificationRepository,
            NotificationService notificationService
    ) {
        this.appointmentRepository = appointmentRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
    }

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    // Runs every 15 minutes to send reminders for appointments scheduled today or tomorrow
    @Scheduled(fixedRate = 900000)
    @Transactional
    public void sendUpcomingAppointmentReminders() {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);

        List<Appointment> upcoming = appointmentRepository.findUpcomingBookedForReminder(today, tomorrow);
        for (Appointment appt : upcoming) {
            boolean alreadySent = notificationRepository.existsByUserIdAndTypeAndReferenceId(
                    appt.getCustomer().getId(),
                    NotificationType.REMINDER,
                    appt.getId()
            );
            if (!alreadySent) {
                notificationService.sendNotification(
                        appt.getCustomer(),
                        "Appointment Reminder",
                        "Reminder: You have an appointment (" + appt.getBookingReference() + ") with "
                                + appt.getProvider().getUser().getFullName() + " on "
                                + appt.getTimeSlot().getSlotDate() + " at " + appt.getTimeSlot().getStartTime() + ".",
                        NotificationType.REMINDER,
                        appt.getId()
                );

                if (eventPublisher != null) {
                    eventPublisher.publishEvent(new AppointmentSmsEvent(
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
                    ));
                }
            }
        }
    }
}
