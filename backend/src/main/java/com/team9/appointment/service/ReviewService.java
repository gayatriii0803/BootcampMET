package com.team9.appointment.service;

import com.team9.appointment.dto.review.CreateReviewRequest;
import com.team9.appointment.dto.review.ReviewResponseDto;
import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.ProviderReview;
import com.team9.appointment.entity.enums.AppointmentStatus;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.ProviderReviewRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

    private final ProviderReviewRepository reviewRepository;
    private final AppointmentRepository appointmentRepository;
    private AuditLogService auditLogService;
    private LoyaltyService loyaltyService;

    public ReviewService(
            ProviderReviewRepository reviewRepository,
            AppointmentRepository appointmentRepository
    ) {
        this.reviewRepository = reviewRepository;
        this.appointmentRepository = appointmentRepository;
    }

    @Autowired(required = false)
    public void setAuditLogService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setLoyaltyService(LoyaltyService loyaltyService) {
        this.loyaltyService = loyaltyService;
    }

    @Transactional
    public ReviewResponseDto createReview(Long customerId, CreateReviewRequest request) {
        Appointment appt = appointmentRepository.findByIdWithDetails(request.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        if (!appt.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You can only review your own appointments");
        }
        if (appt.getStatus() != AppointmentStatus.COMPLETED) {
            throw new BadRequestException("You can only rate an appointment after it is COMPLETED");
        }
        if (reviewRepository.existsByAppointmentId(appt.getId())) {
            throw new ConflictException("You have already reviewed this appointment");
        }

        ProviderReview review = new ProviderReview();
        review.setAppointment(appt);
        review.setCustomer(appt.getCustomer());
        review.setProvider(appt.getProvider());
        review.setRating(request.getRating());
        review.setComment(request.getComment() != null ? request.getComment().trim() : null);
        review.setVisible(true);

        ProviderReview saved = reviewRepository.save(review);
        if (auditLogService != null) {
            auditLogService.log(
                    appt.getCustomer().getId(),
                    appt.getCustomer().getEmail(),
                    appt.getCustomer().getRole() != null ? appt.getCustomer().getRole().name() : "CUSTOMER",
                    "REVIEW_SUBMITTED",
                    "REVIEW",
                    saved.getId(),
                    appt.getBookingReference(),
                    "Submitted " + saved.getRating() + "-star review for " + appt.getProvider().getUser().getFullName()
            );
        }
        if (loyaltyService != null) {
            loyaltyService.awardForFeedback(appt.getCustomer(), saved.getId(), appt.getBookingReference());
        }
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<ReviewResponseDto> getProviderReviews(Long providerId) {
        return reviewRepository.findByProviderIdWithCustomer(providerId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewResponseDto> getAllReviewsForAdmin() {
        return reviewRepository.findAllWithDetails()
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public ReviewResponseDto moderateReview(
            Long reviewId,
            boolean visible,
            String moderationNote,
            CustomUserDetails actor
    ) {
        ProviderReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        review.setVisible(visible);
        review.setModerationNote(moderationNote != null ? moderationNote.trim() : null);
        ProviderReview saved = reviewRepository.save(review);

        if (auditLogService != null) {
            auditLogService.log(
                    actor,
                    "REVIEW_MODERATED",
                    "REVIEW",
                    saved.getId(),
                    saved.getAppointment().getBookingReference(),
                    "Admin set review #" + saved.getId() + " visible=" + visible
                            + (moderationNote != null ? " (" + moderationNote.trim() + ")" : "")
            );
        }
        return toDto(saved);
    }

    @Transactional
    public void deleteReview(Long reviewId, CustomUserDetails actor) {
        ProviderReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        String ref = review.getAppointment() != null ? review.getAppointment().getBookingReference() : "REV-" + reviewId;
        reviewRepository.delete(review);
        if (auditLogService != null) {
            auditLogService.log(
                    actor,
                    "REVIEW_DELETED",
                    "REVIEW",
                    reviewId,
                    ref,
                    "Deleted review #" + reviewId
            );
        }
    }

    private ReviewResponseDto toDto(ProviderReview r) {
        ReviewResponseDto dto = new ReviewResponseDto();
        dto.setId(r.getId());
        dto.setAppointmentId(r.getAppointment().getId());
        dto.setBookingReference(r.getAppointment().getBookingReference());
        dto.setProviderId(r.getProvider().getId());
        if (r.getProvider().getUser() != null) {
            dto.setProviderName(r.getProvider().getUser().getFullName());
        }
        dto.setCustomerName(r.getCustomer().getFullName());
        dto.setRating(r.getRating());
        dto.setComment(r.getComment());
        dto.setVisible(r.getVisible());
        dto.setModerationNote(r.getModerationNote());
        dto.setCreatedAt(r.getCreatedAt());
        return dto;
    }
}
