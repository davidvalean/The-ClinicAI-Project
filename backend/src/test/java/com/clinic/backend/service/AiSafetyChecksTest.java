package com.clinic.backend.service;

import com.clinic.backend.config.AiProperties;
import com.clinic.backend.dto.ChatMessageDto;
import com.clinic.backend.entity.ChatMessage;
import com.clinic.backend.entity.ChatRole;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.DailyLimitExceededException;
import com.clinic.backend.repository.ChatMessageRepository;
import com.clinic.backend.repository.SpecialtyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests for the two safety checks of the AI chat: the backend emergency detection
// and the daily message limit. The LLM client is a mock, so no real model is ever called.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AiSafetyChecksTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 15, 30);
    private static final int LIMIT = 20;
    private static final String NORMAL_REPLY =
            "{\"message\":\"Vă recomand un cardiolog.\",\"recommendedSpecialtyId\":1,\"urgent\":false}";

    @Mock
    private LlmClient llmClient;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private SpecialtyRepository specialtyRepository;

    @Captor
    private ArgumentCaptor<List<ChatMessage>> savedCaptor;

    private User patient;

    @BeforeEach
    void setUp() {
        patient = new User();
        patient.setId(7L);
        patient.setRole(Role.PATIENT);

        when(specialtyRepository.findAll()).thenReturn(List.of(new Specialty(1L, "Cardiologie", "Inimă")));
        when(chatMessageRepository.findRecent(eq(7L), any())).thenReturn(List.of());
        when(llmClient.complete(anyList())).thenReturn(NORMAL_REPLY);
    }

    private AiService service(int dailyLimit) {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        AiProperties properties = new AiProperties("key", "http://localhost", "model", null,
                Duration.ofSeconds(5), 10, dailyLimit);
        return new AiService(llmClient, chatMessageRepository, specialtyRepository, properties,
                new EmergencyDetectionService(), clock);
    }

    private void messagesSentToday(long count) {
        when(chatMessageRepository.countByUserIdAndRoleAndCreatedAtGreaterThanEqual(
                eq(7L), eq(ChatRole.USER), any())).thenReturn(count);
    }

    // ---------- emergency detection ----------

    @ParameterizedTest
    @ValueSource(strings = {
            "Am o durere în piept de o oră",
            "NU POT RESPIRA",
            "My father passed out in the kitchen",
            "Cred că bunica a făcut un AVC"
    })
    void emergencyMessageGets112AnswerWithoutCallingTheModel(String text) {
        ChatMessageDto reply = service(LIMIT).chat(text, patient);

        assertThat(reply.urgent()).isTrue();
        assertThat(reply.content()).isEqualTo(AiService.EMERGENCY_MESSAGE).contains("112");
        assertThat(reply.recommendedSpecialtyId()).isNull();
        verify(llmClient, never()).complete(anyList());
    }

    @Test
    void emergencyConversationIsSavedInTheHistory() {
        service(LIMIT).chat("  Am dureri în piept  ", patient);

        verify(chatMessageRepository).saveAll(savedCaptor.capture());
        List<ChatMessage> saved = savedCaptor.getValue();
        assertThat(saved).extracting(ChatMessage::getRole).containsExactly(ChatRole.USER, ChatRole.ASSISTANT);
        assertThat(saved.get(0).getContent()).isEqualTo("Am dureri în piept");
        assertThat(saved.get(1).isUrgent()).isTrue();
        assertThat(saved.get(1).getRecommendedSpecialty()).isNull();
        assertThat(saved.get(1).getCreatedAt()).isAfter(saved.get(0).getCreatedAt());
    }

    @Test
    void emergencyIsAnsweredEvenWhenTheDailyLimitIsReached() {
        messagesSentToday(LIMIT);

        ChatMessageDto reply = service(LIMIT).chat("Nu mai pot respira", patient);

        assertThat(reply.urgent()).isTrue();
        verify(llmClient, never()).complete(anyList());
    }

    @Test
    void normalMessageStillGoesToTheModel() {
        ChatMessageDto reply = service(LIMIT).chat("Am palpitații când urc scările", patient);

        assertThat(reply.urgent()).isFalse();
        assertThat(reply.recommendedSpecialtyId()).isEqualTo(1L);
        verify(llmClient).complete(anyList());
    }

    // ---------- daily limit ----------

    @Test
    void messageBelowTheLimitIsAnswered() {
        messagesSentToday(LIMIT - 1);

        ChatMessageDto reply = service(LIMIT).chat("Mă doare genunchiul", patient);

        assertThat(reply.content()).isEqualTo("Vă recomand un cardiolog.");
        verify(llmClient).complete(anyList());
    }

    @Test
    void messageOverTheLimitIsRejectedBeforeCallingTheModel() {
        messagesSentToday(LIMIT);

        assertThatThrownBy(() -> service(LIMIT).chat("Mă doare genunchiul", patient))
                .isInstanceOf(DailyLimitExceededException.class)
                .hasMessageContaining("20 messages per day");
        verify(llmClient, never()).complete(anyList());
        verify(chatMessageRepository, never()).saveAll(any());
    }

    @Test
    void onlyMessagesSentSinceMidnightAreCounted() {
        messagesSentToday(0);

        service(LIMIT).chat("Mă doare genunchiul", patient);

        verify(chatMessageRepository).countByUserIdAndRoleAndCreatedAtGreaterThanEqual(
                7L, ChatRole.USER, NOW.toLocalDate().atStartOfDay());
    }

    @Test
    void limitZeroMeansNoLimit() {
        service(0).chat("Mă doare genunchiul", patient);

        verify(chatMessageRepository, never()).countByUserIdAndRoleAndCreatedAtGreaterThanEqual(
                anyLong(), any(), any());
        verify(llmClient).complete(anyList());
    }
}
