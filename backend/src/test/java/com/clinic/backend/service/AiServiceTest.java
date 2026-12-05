package com.clinic.backend.service;

import com.clinic.backend.config.AiProperties;
import com.clinic.backend.dto.ChatMessageDto;
import com.clinic.backend.entity.ChatMessage;
import com.clinic.backend.entity.ChatRole;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.AiUnavailableException;
import com.clinic.backend.repository.ChatMessageRepository;
import com.clinic.backend.repository.SpecialtyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Pure unit test: the LLM client and the repositories are mocks, so Groq is never called.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AiServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 12, 0);

    @Mock
    private LlmClient llmClient;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private SpecialtyRepository specialtyRepository;

    @Captor
    private ArgumentCaptor<List<ChatMessage>> savedCaptor;

    @Captor
    private ArgumentCaptor<List<LlmClient.Message>> promptCaptor;

    private AiService service;
    private User patient;
    private Specialty cardiology;
    private Specialty dermatology;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        AiProperties properties = new AiProperties("key", "http://localhost", "model", null, Duration.ofSeconds(5), 10, 20);
        service = new AiService(llmClient, chatMessageRepository, specialtyRepository, properties,
                new EmergencyDetectionService(), fixedClock);

        patient = new User();
        patient.setId(7L);
        patient.setRole(Role.PATIENT);

        cardiology = new Specialty(1L, "Cardiologie", "Inimă și vase de sânge");
        dermatology = new Specialty(2L, "Dermatologie", "Piele");
        when(specialtyRepository.findAll()).thenReturn(List.of(cardiology, dermatology));
        when(chatMessageRepository.findRecent(eq(7L), any())).thenReturn(List.of());
    }

    @Test
    void validReplyRecommendsSpecialtyAndSavesBothMessages() {
        when(llmClient.complete(anyList())).thenReturn(
                "{\"message\":\"Vă recomand un dermatolog.\",\"recommendedSpecialtyId\":2,\"urgent\":false}");

        ChatMessageDto reply = service.chat("  Am o eczemă pe mână  ", patient);

        assertThat(reply.role()).isEqualTo(ChatRole.ASSISTANT);
        assertThat(reply.content()).isEqualTo("Vă recomand un dermatolog.");
        assertThat(reply.recommendedSpecialtyId()).isEqualTo(2L);
        assertThat(reply.recommendedSpecialtyName()).isEqualTo("Dermatologie");
        assertThat(reply.urgent()).isFalse();

        verify(chatMessageRepository).saveAll(savedCaptor.capture());
        List<ChatMessage> saved = savedCaptor.getValue();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getRole()).isEqualTo(ChatRole.USER);
        assertThat(saved.get(0).getContent()).isEqualTo("Am o eczemă pe mână");
        assertThat(saved.get(1).getRole()).isEqualTo(ChatRole.ASSISTANT);
        assertThat(saved.get(1).getUser()).isSameAs(patient);
    }

    @Test
    void unknownSpecialtyIdFromModelIsIgnored() {
        when(llmClient.complete(anyList())).thenReturn(
                "{\"message\":\"Mergeți la ortopedie.\",\"recommendedSpecialtyId\":99,\"urgent\":false}");

        ChatMessageDto reply = service.chat("Mă doare genunchiul", patient);

        assertThat(reply.recommendedSpecialtyId()).isNull();
        assertThat(reply.content()).isEqualTo("Mergeți la ortopedie.");
    }

    @Test
    void urgentReplyNeverRecommendsSpecialty() {
        when(llmClient.complete(anyList())).thenReturn(
                "{\"message\":\"Sunați imediat la 112!\",\"recommendedSpecialtyId\":1,\"urgent\":true}");

        // A message without emergency keywords, so it reaches the model and the model decides it is urgent.
        ChatMessageDto reply = service.chat("Mă simt foarte rău și amețit", patient);

        assertThat(reply.urgent()).isTrue();
        assertThat(reply.recommendedSpecialtyId()).isNull();
    }

    @Test
    void blankMessageFromModelIsReplacedWithFallback() {
        when(llmClient.complete(anyList())).thenReturn(
                "{\"message\":\"  \",\"recommendedSpecialtyId\":null,\"urgent\":false}");

        ChatMessageDto reply = service.chat("Nu mă simt bine", patient);

        assertThat(reply.content()).startsWith("I could not fully understand");
    }

    @Test
    void invalidJsonThrowsAndSavesNothing() {
        when(llmClient.complete(anyList())).thenReturn("Sigur, iată un răspuns fără JSON");

        assertThatThrownBy(() -> service.chat("Mă doare capul", patient))
                .isInstanceOf(AiUnavailableException.class);
        verify(chatMessageRepository, never()).saveAll(any());
    }

    @Test
    void providerFailureSavesNothing() {
        when(llmClient.complete(anyList())).thenThrow(new AiUnavailableException("down"));

        assertThatThrownBy(() -> service.chat("Mă doare capul", patient))
                .isInstanceOf(AiUnavailableException.class);
        verify(chatMessageRepository, never()).saveAll(any());
    }

    @Test
    void promptContainsSpecialtiesAndPreviousMessagesInOrder() {
        ChatMessage older = chatMessage(1L, ChatRole.USER, "Am febră", NOW.minusMinutes(5));
        ChatMessage newer = chatMessage(2L, ChatRole.ASSISTANT, "De când aveți febră?", NOW.minusMinutes(4));
        // The repository returns newest first; the service must put them back in chronological order.
        when(chatMessageRepository.findRecent(eq(7L), any())).thenReturn(List.of(newer, older));
        when(llmClient.complete(anyList())).thenReturn(
                "{\"message\":\"Ok\",\"recommendedSpecialtyId\":null,\"urgent\":false}");

        service.chat("De două zile", patient);

        verify(llmClient).complete(promptCaptor.capture());
        List<LlmClient.Message> prompt = promptCaptor.getValue();
        assertThat(prompt).hasSize(4);
        assertThat(prompt.get(0).role()).isEqualTo("system");
        assertThat(prompt.get(0).content()).contains("id 1: Cardiologie", "id 2: Dermatologie", "112");
        assertThat(prompt.get(1)).isEqualTo(LlmClient.Message.user("Am febră"));
        assertThat(prompt.get(2)).isEqualTo(LlmClient.Message.assistant("De când aveți febră?"));
        assertThat(prompt.get(3)).isEqualTo(LlmClient.Message.user("De două zile"));
    }

    private ChatMessage chatMessage(Long id, ChatRole role, String content, LocalDateTime createdAt) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setUser(patient);
        message.setRole(role);
        message.setContent(content);
        message.setCreatedAt(createdAt);
        return message;
    }
}
