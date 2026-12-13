package com.team9.appointment.service;

import com.team9.appointment.dto.auth.AuthResponse;
import com.team9.appointment.dto.auth.ChangePasswordRequest;
import com.team9.appointment.dto.auth.ForgotPasswordRequest;
import com.team9.appointment.dto.auth.LoginRequest;
import com.team9.appointment.dto.auth.RegisterRequest;
import com.team9.appointment.dto.auth.ResetPasswordRequest;
import com.team9.appointment.dto.auth.UpdateProfileRequest;
import com.team9.appointment.dto.auth.UserSummaryDto;
import com.team9.appointment.entity.Branch;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.BranchRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.security.JwtUtil;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final ProviderRepository providerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final AuditLogService auditLogService;
    private EmailNotificationService emailNotificationService;
    private SmsNotificationService smsNotificationService;
    private BranchRepository branchRepository;
    private LoyaltyService loyaltyService;

    public AuthService(
            UserRepository userRepository,
            ProviderRepository providerRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtUtil jwtUtil,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setEmailNotificationService(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    @Autowired(required = false)
    public void setSmsNotificationService(SmsNotificationService smsNotificationService) {
        this.smsNotificationService = smsNotificationService;
    }

    @Autowired(required = false)
    public void setBranchRepository(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    @Autowired(required = false)
    public void setLoyaltyService(LoyaltyService loyaltyService) {
        this.loyaltyService = loyaltyService;
    }

    @Transactional
    public UserSummaryDto register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        Role requestedRole = request.getRole() != null ? request.getRole() : Role.CUSTOMER;
        if (requestedRole == Role.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be created via public registration");
        }

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        user.setRole(requestedRole);
        user.setIsActive(true);

        User referrer = null;
        if (hasText(request.getReferralCode())) {
            referrer = userRepository.findByReferralCodeIgnoreCase(request.getReferralCode().trim()).orElse(null);
            if (referrer != null) {
                user.setReferredByUserId(referrer.getId());
            }
        }

        User savedUser = userRepository.save(user);
        if (savedUser.getReferralCode() == null || savedUser.getReferralCode().isBlank()) {
            savedUser.setReferralCode(LoyaltyService.generateReferralCode(savedUser.getId()));
            savedUser = userRepository.save(savedUser);
        }
        if (referrer != null && loyaltyService != null) {
            loyaltyService.awardForReferral(referrer, savedUser);
        }

        Long providerId = null;
        if (requestedRole == Role.PROVIDER) {
            Provider provider = new Provider();
            provider.setUser(savedUser);
            provider.setSpecialization(
                    hasText(request.getSpecialization()) ? request.getSpecialization().trim() : "General Consultation"
            );
            provider.setDepartmentOrCategory(
                    hasText(request.getDepartmentOrCategory()) ? request.getDepartmentOrCategory().trim() : "General"
            );
            Branch assignedBranch = null;
            if (request.getBranchId() != null && branchRepository != null) {
                assignedBranch = branchRepository.findById(request.getBranchId()).orElse(null);
            }
            provider.setBranch(assignedBranch);
            provider.setClinicOrLocation(
                    hasText(request.getClinicOrLocation())
                            ? request.getClinicOrLocation().trim()
                            : (assignedBranch != null ? assignedBranch.getName() + " - " + assignedBranch.getCity() : "Main Center")
            );
            provider.setAvgServiceMinutes(
                    request.getAvgServiceMinutes() != null && request.getAvgServiceMinutes() > 0
                            ? request.getAvgServiceMinutes()
                            : 15
            );
            provider.setBio(request.getBio());
            provider.setIsAvailable(true);
            providerId = providerRepository.save(provider).getId();
        }

        if (auditLogService != null) {
            auditLogService.log(
                    savedUser.getId(),
                    savedUser.getEmail(),
                    savedUser.getRole().name(),
                    "USER_REGISTERED",
                    "USER",
                    savedUser.getId(),
                    "USR-" + savedUser.getId(),
                    "Registered new " + savedUser.getRole().name() + " account"
            );
        }
        if (emailNotificationService != null) {
            emailNotificationService.sendRegistrationConfirmationEmail(savedUser);
        }
        if (smsNotificationService != null) {
            smsNotificationService.sendRegistrationSms(savedUser);
        }
        return toUserSummary(savedUser, providerId);
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword())
        );

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        User user = userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Long providerId = resolveProviderId(user);
        String token = jwtUtil.generateToken(userDetails);
        if (auditLogService != null) {
            auditLogService.log(
                    user.getId(),
                    user.getEmail(),
                    user.getRole().name(),
                    "USER_LOGIN",
                    "USER",
                    user.getId(),
                    "USR-" + user.getId(),
                    "User signed in"
            );
        }
        return new AuthResponse(token, toUserSummary(user, providerId));
    }

    public UserSummaryDto getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toUserSummary(user, resolveProviderId(user));
    }

    @Transactional
    public UserSummaryDto updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setFullName(request.getFullName().trim());
        user.setPhone(request.getPhone() != null && !request.getPhone().trim().isEmpty()
                ? request.getPhone().trim()
                : null);
        if (request.getEmailNotificationsEnabled() != null) {
            user.setEmailNotificationsEnabled(request.getEmailNotificationsEnabled());
        }
        if (request.getSmsNotificationsEnabled() != null) {
            user.setSmsNotificationsEnabled(request.getSmsNotificationsEnabled());
        }
        if (request.getRemindersEnabled() != null) {
            user.setRemindersEnabled(request.getRemindersEnabled());
        }
        if (Boolean.TRUE.equals(request.getRemoveProfileImage())) {
            user.setProfileImageUrl(null);
        } else if (request.getProfileImageUrl() != null) {
            String cleanImg = request.getProfileImageUrl().trim();
            if (cleanImg.isEmpty()) {
                user.setProfileImageUrl(null);
            } else {
                boolean allowedPrefix = cleanImg.startsWith("data:image/")
                        || cleanImg.startsWith("https://")
                        || cleanImg.startsWith("http://");
                if (!allowedPrefix || cleanImg.length() > 600_000) {
                    throw new BadRequestException("Profile image must be a valid image URL or image file under 450KB");
                }
                user.setProfileImageUrl(cleanImg);
            }
        }
        User saved = userRepository.save(user);
        return toUserSummary(saved, resolveProviderId(saved));
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        if (auditLogService != null) {
            auditLogService.log(
                    user.getId(),
                    user.getEmail(),
                    user.getRole().name(),
                    "PASSWORD_CHANGED",
                    "USER",
                    user.getId(),
                    "USR-" + user.getId(),
                    "Account password updated"
            );
        }
    }

    @Transactional
    public void requestPasswordReset(ForgotPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            // Return cleanly to avoid revealing which email addresses exist
            return;
        }
        String otp = String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
        user.setResetCodeHash(passwordEncoder.encode(otp));
        user.setResetCodeExpiresAt(LocalDateTime.now().plusMinutes(15));
        userRepository.save(user);

        if (emailNotificationService != null) {
            emailNotificationService.sendPasswordResetEmail(user, otp);
        }
        if (smsNotificationService != null) {
            smsNotificationService.sendPasswordResetSms(user, otp);
        }
        if (auditLogService != null) {
            auditLogService.log(
                    user.getId(),
                    user.getEmail(),
                    user.getRole().name(),
                    "PASSWORD_RESET_REQUESTED",
                    "USER",
                    user.getId(),
                    "USR-" + user.getId(),
                    "Password reset verification code issued (valid 15 mins)"
            );
        }
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BadRequestException("Invalid email address or verification code"));

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new BadRequestException("This account is disabled. Please contact support.");
        }
        if (user.getResetCodeHash() == null || user.getResetCodeExpiresAt() == null) {
            throw new BadRequestException("No active reset code found. Please request a new reset code.");
        }
        if (user.getResetCodeExpiresAt().isBefore(LocalDateTime.now())) {
            user.setResetCodeHash(null);
            user.setResetCodeExpiresAt(null);
            userRepository.save(user);
            throw new BadRequestException("Reset verification code has expired. Please request a new one.");
        }
        if (!passwordEncoder.matches(request.getOtpCode().trim(), user.getResetCodeHash())) {
            throw new BadRequestException("Invalid verification code. Please check your email and try again.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setResetCodeHash(null);
        user.setResetCodeExpiresAt(null);
        userRepository.save(user);

        if (auditLogService != null) {
            auditLogService.log(
                    user.getId(),
                    user.getEmail(),
                    user.getRole().name(),
                    "PASSWORD_RESET_COMPLETED",
                    "USER",
                    user.getId(),
                    "USR-" + user.getId(),
                    "Password reset via email verification code"
            );
        }
    }

    private Long resolveProviderId(User user) {
        if (user.getRole() != Role.PROVIDER) {
            return null;
        }
        return providerRepository.findByUserId(user.getId())
                .map(Provider::getId)
                .orElse(null);
    }

    private UserSummaryDto toUserSummary(User user, Long providerId) {
        UserSummaryDto summary = new UserSummaryDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getIsActive(),
                providerId
        );
        summary.setEmailNotificationsEnabled(user.getEmailNotificationsEnabled());
        summary.setSmsNotificationsEnabled(user.getSmsNotificationsEnabled());
        summary.setRemindersEnabled(user.getRemindersEnabled());
        summary.setProfileImageUrl(user.getProfileImageUrl());
        return summary;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
