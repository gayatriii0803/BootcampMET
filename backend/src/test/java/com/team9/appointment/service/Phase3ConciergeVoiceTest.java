package com.team9.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.team9.appointment.dto.chatbot.ChatbotResponseDto;
import com.team9.appointment.dto.provider.ProviderResponseDto;
import com.team9.appointment.dto.slot.SlotRecommendationDto;
import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.Role;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class Phase3ConciergeVoiceTest {

    @Mock private ProviderService providerService;
    @Mock private RecommendationService recommendationService;
    @Mock private AppointmentService appointmentService;
    @Mock private QueueService queueService;
    @Mock private AuditLogService auditLogService;

    @Test
    void conciergeFiltersAfterFivePmAndPrefersLeastWaitSlotsWithoutAutoMutating() {
        ChatbotService service = new ChatbotService(
                providerService, recommendationService, appointmentService, queueService, auditLogService
        );

        ProviderResponseDto prov1 = new ProviderResponseDto();
        prov1.setId(5L);
        prov1.setFullName("Dr. Sharma");
        prov1.setDepartmentOrCategory("Cardiology");
        prov1.setSpecialization("Cardiology");
        prov1.setIsAvailable(true);

        LocalDate tomorrow = LocalDate.now().plusDays(1);

        SlotRecommendationDto morningSlot = new SlotRecommendationDto();
        morningSlot.setSlotId(10L);
        morningSlot.setProviderId(5L);
        morningSlot.setProviderName("Dr. Sharma");
        morningSlot.setSpecialization("Cardiology");
        morningSlot.setSlotDate(tomorrow);
        morningSlot.setStartTime(LocalTime.of(10, 0));
        morningSlot.setEndTime(LocalTime.of(10, 30));
        morningSlot.setCrowdLevel("LOW");
        morningSlot.setRemainingCapacity(2);
        morningSlot.setAvgServiceMinutes(15);
        morningSlot.setScore(95);
        morningSlot.setExplanation("Morning open slot");

        SlotRecommendationDto eveningBusy = new SlotRecommendationDto();
        eveningBusy.setSlotId(11L);
        eveningBusy.setProviderId(5L);
        eveningBusy.setProviderName("Dr. Sharma");
        eveningBusy.setSpecialization("Cardiology");
        eveningBusy.setSlotDate(tomorrow);
        eveningBusy.setStartTime(LocalTime.of(17, 30));
        eveningBusy.setEndTime(LocalTime.of(18, 0));
        eveningBusy.setCrowdLevel("HIGH");
        eveningBusy.setRemainingCapacity(1);
        eveningBusy.setAvgServiceMinutes(20);
        eveningBusy.setScore(85);
        eveningBusy.setExplanation("Moderate crowd");

        SlotRecommendationDto eveningQuiet = new SlotRecommendationDto();
        eveningQuiet.setSlotId(12L);
        eveningQuiet.setProviderId(6L);
        eveningQuiet.setProviderName("Dr. Patel");
        eveningQuiet.setSpecialization("Cardiology");
        eveningQuiet.setSlotDate(tomorrow);
        eveningQuiet.setStartTime(LocalTime.of(18, 0));
        eveningQuiet.setEndTime(LocalTime.of(18, 30));
        eveningQuiet.setCrowdLevel("LOW");
        eveningQuiet.setRemainingCapacity(3);
        eveningQuiet.setAvgServiceMinutes(10);
        eveningQuiet.setScore(80);
        eveningQuiet.setExplanation("Least crowded evening slot");

        when(providerService.searchProviders(null, null, false)).thenReturn(List.of(prov1));
        when(recommendationService.getRecommendations(eq(tomorrow), any(), any(), any(), eq(12)))
                .thenReturn(List.of(morningSlot, eveningBusy, eveningQuiet));

        User customer = new User();
        customer.setId(44L);
        customer.setFullName("Ananya");
        customer.setEmail("ananya@test.com");
        customer.setRole(Role.CUSTOMER);
        customer.setIsActive(true);

        ChatbotResponseDto resp = service.processMessage(
                "I need an appointment tomorrow after 5 PM with the least waiting time",
                "VOICE",
                new CustomUserDetails(customer)
        );

        assertEquals(LocalTime.of(17, 0), resp.getParsedEntities().getAfterTime());
        assertTrue(resp.getParsedEntities().isPreferLowWait());
        // Morning 10:00 AM slot filtered out, lowest-wait 6:00 PM slot ranked #1
        assertEquals(2, resp.getSlots().size());
        assertEquals(12L, resp.getSlots().get(0).getSlotId());
        assertNotNull(resp.getSpokenReply());
        assertFalse(resp.isAiEnhanced()); // fallback cleanly when OPENAI_API_KEY is unset
    }
}
