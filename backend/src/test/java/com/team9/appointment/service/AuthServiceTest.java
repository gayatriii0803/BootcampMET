package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.auth.ForgotPasswordRequest;
import com.team9.appointment.dto.auth.RegisterRequest;
import com.team9.appointment.dto.auth.ResetPasswordRequest;
import com.team9.appointment.dto.auth.UpdateProfileRequest;
import com.team9.appointment.dto.auth.UserSummaryDto;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.exception.BadRequestException;
import com.team9.appointment.exception.ConflictException;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.UserRepository;
import com.team9.appointment.security.JwtUtil;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ProviderRepository providerRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private AuthService authService;

    @Test
    void register_savesUserWithoutIssuingJwt() {
        EmailNotificationService emailService = mock(EmailNotificationService.class);
        SmsNotificationService smsService = mock(SmsNotificationService.class);
        authService.setEmailNotificationService(emailService);
        authService.setSmsNotificationService(smsService);

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Aarav Sharma");
        request.setEmail("Aarav@Example.com");
        request.setPassword("Password123");
        request.setPhone("9876543210");
        request.setRole(Role.CUSTOMER);

        when(userRepository.existsByEmail("aarav@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("hashed-pw");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });

        UserSummaryDto result = authService.register(request);

        assertNotNull(result);
        assertEquals(42L, result.getId());
        assertEquals("aarav@example.com", result.getEmail());
        assertEquals(Role.CUSTOMER, result.getRole());
        verify(jwtUtil, never()).generateToken(any());
        verify(emailService).sendRegistrationConfirmationEmail(any(User.class));
        verify(smsService).sendRegistrationSms(any(User.class));
    }

    @Test
    void register_throwsConflictForDuplicateEmail() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Aarav Sharma");
        request.setEmail("aarav@example.com");
        request.setPassword("Password123");

        when(userRepository.existsByEmail("aarav@example.com")).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    void requestPasswordReset_hashesOtpAndSendsEmail() {
        EmailNotificationService emailService = mock(EmailNotificationService.class);
        SmsNotificationService smsService = mock(SmsNotificationService.class);
        authService.setEmailNotificationService(emailService);
        authService.setSmsNotificationService(smsService);

        User user = new User();
        user.setId(7L);
        user.setEmail("aarav@example.com");
        user.setPhone("9876543210");
        user.setRole(Role.CUSTOMER);
        user.setIsActive(true);

        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("Aarav@Example.com");

        when(userRepository.findByEmail("aarav@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-otp");

        authService.requestPasswordReset(request);

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetEmail(eq(user), otpCaptor.capture());
        verify(smsService).sendPasswordResetSms(eq(user), eq(otpCaptor.getValue()));
        assertTrue(otpCaptor.getValue().matches("\\d{6}"));
        assertEquals("hashed-otp", user.getResetCodeHash());
        assertNotNull(user.getResetCodeExpiresAt());
        verify(userRepository).save(user);
    }

    @Test
    void requestPasswordReset_ignoresUnknownEmailSilently() {
        EmailNotificationService emailService = mock(EmailNotificationService.class);
        authService.setEmailNotificationService(emailService);

        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("missing@example.com");

        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        authService.requestPasswordReset(request);

        verify(userRepository, never()).save(any());
        verify(emailService, never()).sendPasswordResetEmail(any(), anyString());
    }

    @Test
    void resetPassword_updatesPasswordAndClearsOtp() {
        User user = new User();
        user.setId(8L);
        user.setEmail("aarav@example.com");
        user.setRole(Role.CUSTOMER);
        user.setIsActive(true);
        user.setPasswordHash("old-hash");
        user.setResetCodeHash("hashed-otp");
        user.setResetCodeExpiresAt(LocalDateTime.now().plusMinutes(10));

        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setEmail("Aarav@Example.com");
        request.setOtpCode("654321");
        request.setNewPassword("NewPassword123");

        when(userRepository.findByEmail("aarav@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("654321", "hashed-otp")).thenReturn(true);
        when(passwordEncoder.encode("NewPassword123")).thenReturn("new-hashed-pw");

        authService.resetPassword(request);

        assertEquals("new-hashed-pw", user.getPasswordHash());
        assertNull(user.getResetCodeHash());
        assertNull(user.getResetCodeExpiresAt());
        verify(userRepository).save(user);
    }

    @Test
    void resetPassword_rejectsExpiredOrInvalidOtp() {
        User expiredUser = new User();
        expiredUser.setId(9L);
        expiredUser.setEmail("expired@example.com");
        expiredUser.setRole(Role.CUSTOMER);
        expiredUser.setIsActive(true);
        expiredUser.setResetCodeHash("hashed-otp");
        expiredUser.setResetCodeExpiresAt(LocalDateTime.now().minusMinutes(1));

        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setEmail("expired@example.com");
        request.setOtpCode("123456");
        request.setNewPassword("NewPassword123");

        when(userRepository.findByEmail("expired@example.com")).thenReturn(Optional.of(expiredUser));

        assertThrows(BadRequestException.class, () -> authService.resetPassword(request));
        assertNull(expiredUser.getResetCodeHash());
        assertNull(expiredUser.getResetCodeExpiresAt());
    }

    @Test
    void updateProfile_savesValidProfileImageAndClearsWhenRemoved() {
        User user = new User();
        user.setId(15L);
        user.setFullName("Priya Nair");
        user.setEmail("provider@example.com");
        user.setRole(Role.PROVIDER);
        user.setIsActive(true);

        when(userRepository.findById(15L)).thenReturn(Optional.of(user));
        when(providerRepository.findByUserId(15L)).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateProfileRequest saveReq = new UpdateProfileRequest();
        saveReq.setFullName("Dr. Priya Nair");
        saveReq.setPhone("9876543210");
        saveReq.setProfileImageUrl("data:image/png;base64,iVBORw0KGgo=");

        UserSummaryDto updated = authService.updateProfile(15L, saveReq);
        assertEquals("data:image/png;base64,iVBORw0KGgo=", updated.getProfileImageUrl());

        UpdateProfileRequest removeReq = new UpdateProfileRequest();
        removeReq.setFullName("Dr. Priya Nair");
        removeReq.setRemoveProfileImage(true);

        UserSummaryDto cleared = authService.updateProfile(15L, removeReq);
        assertNull(cleared.getProfileImageUrl());

        UpdateProfileRequest badReq = new UpdateProfileRequest();
        badReq.setFullName("Dr. Priya Nair");
        badReq.setProfileImageUrl("javascript:alert(1)");
        assertThrows(BadRequestException.class, () -> authService.updateProfile(15L, badReq));
    }
}
