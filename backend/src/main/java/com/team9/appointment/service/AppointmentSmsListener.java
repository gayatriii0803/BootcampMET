package com.team9.appointment.service;

import com.team9.appointment.dto.notification.AppointmentSmsEvent;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.User;
import com.team9.appointment.repository.AppointmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AppointmentSmsListener {

    private final SmsNotificationService smsNotificationService;
    private final EmailNotificationService emailNotificationService;
    private AppointmentRepository appointmentRepository;

    public AppointmentSmsListener(
            SmsNotificationService smsNotificationService,
            EmailNotificationService emailNotificationService
    ) {
        this.smsNotificationService = smsNotificationService;
        this.emailNotificationService = emailNotificationService;
    }

    @Autowired(required = false)
    public void setAppointmentRepository(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAppointmentSmsEvent(AppointmentSmsEvent event) {
        boolean sendSms = true;
        boolean sendEmail = true;
        if (appointmentRepository != null && event != null && event.appointmentId() != null) {
            Appointment appt = appointmentRepository.findByIdWithDetails(event.appointmentId()).orElse(null);
            if (appt != null && appt.getCustomer() != null) {
                User customer = appt.getCustomer();
                sendSms = Boolean.TRUE.equals(customer.getSmsNotificationsEnabled());
                sendEmail = Boolean.TRUE.equals(customer.getEmailNotificationsEnabled());
            }
        }
        if (sendSms) {
            smsNotificationService.sendAppointmentSms(event);
        }
        if (sendEmail) {
            emailNotificationService.sendAppointmentEmail(event);
        }
    }
}
