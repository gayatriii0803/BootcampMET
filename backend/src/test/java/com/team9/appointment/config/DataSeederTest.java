package com.team9.appointment.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.repository.AppointmentRepository;
import com.team9.appointment.repository.UserRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class DataSeederTest {

    @Test
    void startupDoesNotCreateDemoUsersWhenBootstrapEnvVarsAreUnset() {
        UserRepository userRepo = mock(UserRepository.class);
        AppointmentRepository apptRepo = mock(AppointmentRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);

        when(apptRepo.findByQrTokenIsNull()).thenReturn(List.of());

        DataSeeder seeder = new DataSeeder(userRepo, apptRepo, encoder);
        ReflectionTestUtils.setField(seeder, "initialAdminEmail", "");
        ReflectionTestUtils.setField(seeder, "initialAdminPassword", "");
        seeder.run();

        verify(userRepo, never()).save(any());
    }

    @Test
    void startupBootstrapsInitialAdminOnlyWhenExplicitlyConfiguredInEnv() {
        UserRepository userRepo = mock(UserRepository.class);
        AppointmentRepository apptRepo = mock(AppointmentRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);

        when(userRepo.existsByEmail("owner@clinic.org")).thenReturn(false);
        when(encoder.encode("StrongEnvPass!99")).thenReturn("bcrypt-hash");
        when(apptRepo.findByQrTokenIsNull()).thenReturn(List.of());

        DataSeeder seeder = new DataSeeder(userRepo, apptRepo, encoder);
        ReflectionTestUtils.setField(seeder, "initialAdminEmail", "Owner@Clinic.Org");
        ReflectionTestUtils.setField(seeder, "initialAdminPassword", "StrongEnvPass!99");
        ReflectionTestUtils.setField(seeder, "initialAdminName", "Clinic Owner");
        seeder.run();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepo).save(captor.capture());
        assertEquals("owner@clinic.org", captor.getValue().getEmail());
        assertEquals("bcrypt-hash", captor.getValue().getPasswordHash());
        assertEquals(Role.ADMIN, captor.getValue().getRole());
        assertTrue(Boolean.TRUE.equals(captor.getValue().getIsActive()));
    }
}
