package com.team9.appointment.service;

import com.team9.appointment.dto.intelligence.ArrivalEstimateDto;
import com.team9.appointment.dto.intelligence.ArrivalEstimateRequest;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Privacy-preserving location arrival assistant.
 * Never persists user coordinates to the database and enforces appointment ownership.
 */
@Service
public class ArrivalAssistanceService {

    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("h:mm a");

    private final AppointmentRepository appointmentRepository;

    public ArrivalAssistanceService(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional(readOnly = true)
    public ArrivalEstimateDto estimateArrival(ArrivalEstimateRequest req, CustomUserDetails actor) {
        Appointment appt = appointmentRepository.findByIdWithDetails(req.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        boolean isAdmin = actor.getRole() == Role.ADMIN;
        if (!isAdmin && !appt.getCustomer().getId().equals(actor.getId())) {
            throw new AccessDeniedException("You can only calculate arrival times for your own appointments");
        }

        Branch branch = appt.getBranch() != null ? appt.getBranch() : appt.getProvider().getBranch();
        String destLabel = branch != null
                ? branch.getName() + ", " + branch.getAddress() + ", " + branch.getCity()
                : (appt.getProvider().getClinicOrLocation() != null
                        ? appt.getProvider().getClinicOrLocation()
                        : "Main Service Center");

        Double distanceKm = null;
        int travelMinutes;
        String method;

        if (req.getManualTravelMinutes() != null && req.getManualTravelMinutes() > 0) {
            travelMinutes = Math.min(240, Math.max(5, req.getManualTravelMinutes()));
            method = "MANUAL_INPUT";
        } else if (req.getOriginLat() != null && req.getOriginLng() != null
                && branch != null && branch.getLatitude() != null && branch.getLongitude() != null) {
            distanceKm = Math.round(haversineKm(req.getOriginLat(), req.getOriginLng(),
                    branch.getLatitude(), branch.getLongitude()) * 10.0) / 10.0;
            // Urban driving pace (~25 km/h = 2.4 min/km) + 5-min arrival/parking buffer
            travelMinutes = (int) Math.min(180, Math.max(8, Math.round(distanceKm * 2.4) + 5));
            method = "HAVERSINE_GPS";
        } else {
            travelMinutes = 25;
            method = req.getOriginLat() != null ? "GPS_NO_BRANCH_COORDS_FALLBACK" : "DEFAULT_URBAN_ESTIMATE";
        }

        LocalDateTime apptStart = LocalDateTime.of(appt.getTimeSlot().getSlotDate(), appt.getTimeSlot().getStartTime());
        LocalDateTime leaveDt = apptStart.minusMinutes(travelMinutes);
        LocalDateTime now = LocalDateTime.now();
        long minsUntilLeave = Duration.between(now, leaveDt).toMinutes();
        boolean leaveNow = minsUntilLeave <= 15 && Duration.between(now, apptStart).toMinutes() > -15;

        String apptTimeStr = appt.getTimeSlot().getStartTime().format(CLOCK_FMT);
        String advice;
        if (Duration.between(now, apptStart).toMinutes() < 0) {
            advice = "Your appointment at " + apptTimeStr + " has started. Open directions to head over right away.";
        } else if (leaveNow) {
            advice = String.format(
                    "Your appointment is at %s. Estimated travel time is %d minutes. Consider leaving now.",
                    apptTimeStr, travelMinutes
            );
        } else {
            advice = String.format(
                    "Your appointment is at %s. Estimated travel time is %d minutes. Plan to depart around %s.",
                    apptTimeStr, travelMinutes, leaveDt.toLocalTime().format(CLOCK_FMT)
            );
        }

        String destParam = (branch != null && branch.getLatitude() != null && branch.getLongitude() != null)
                ? branch.getLatitude() + "," + branch.getLongitude()
                : URLEncoder.encode(destLabel, StandardCharsets.UTF_8);

        StringBuilder dirUrl = new StringBuilder("https://www.google.com/maps/dir/?api=1&travelmode=driving&destination=")
                .append(destParam);
        if (req.getOriginLat() != null && req.getOriginLng() != null) {
            dirUrl.append("&origin=").append(req.getOriginLat()).append(",").append(req.getOriginLng());
        }

        ArrivalEstimateDto dto = new ArrivalEstimateDto();
        dto.setAppointmentId(appt.getId());
        dto.setBookingReference(appt.getBookingReference());
        dto.setDestinationLabel(destLabel);
        dto.setAppointmentDate(appt.getTimeSlot().getSlotDate());
        dto.setAppointmentTime(appt.getTimeSlot().getStartTime());
        dto.setEstimatedTravelMinutes(travelMinutes);
        dto.setDistanceKm(distanceKm);
        dto.setEstimationMethod(method);
        dto.setRecommendedDepartureTime(leaveDt.toLocalTime());
        dto.setArrivalAdvice(advice);
        dto.setDirectionsUrl(dirUrl.toString());
        dto.setShouldLeaveNow(leaveNow);
        return dto;
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
