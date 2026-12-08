package com.clinic.backend.service;

import com.clinic.backend.dto.AiSeverity;
import com.clinic.backend.dto.AiSummaryDto;
import com.clinic.backend.dto.ChatMessageDto;
import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.ChatMessage;
import com.clinic.backend.entity.ChatRole;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.AiUnavailableException;
import com.clinic.backend.exception.ResourceNotFoundException;
import com.clinic.backend.repository.AppointmentRepository;
import com.clinic.backend.repository.ChatMessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

// Pure unit test: the LLM client and the repositories are mocks, so Groq is never called.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppointmentAiServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 12, 0);
    private static final long APPOINTMENT_ID = 5L;

    private static final String VALID_REPLY = """
            {"severity": "MEDIUM", "symptoms": ["Headache for 3 days, moderate", "  ", "Nausea"],
             "summary": "The patient reports a moderate headache for three days, with nausea."}
            """;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private LlmClient llmClient;

    @Captor
    private ArgumentCaptor<List<LlmClient.Message>> promptCaptor;

    private AppointmentAiService service;

    private User patient;
    private User doctorUser;
    private User otherDoctorUser;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new AppointmentAiService(appointmentRepository, chatMessageRepository, llmClient, fixedClock);

        patient = user(7L, Role.PATIENT);
        doctorUser = user(10L, Role.DOCTOR);
        otherDoctorUser = user(20L, Role.DOCTOR);

        Doctor doctor = new Doctor();
        doctor.setId(1L);
        doctor.setUser(doctorUser);

        appointment = new Appointment();
        appointment.setId(APPOINTMENT_ID);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setStatus(AppointmentStatus.SCHEDULED);
        appointment.setStartTime(NOW.plusDays(1));
        appointment.setEndTime(NOW.plusDays(1).plus(Appointment.DURATION));

        when(appointmentRepository.findWithPatientById(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
    }

    // ---------- access ----------

    @Test
    void doctorOfTheAppointmentSeesTheConversationOldestFirst() {
        givenMessages(
                message(1L, ChatRole.USER, "I have a headache", false),
                message(2L, ChatRole.ASSISTANT, "Since when?", false));

        List<ChatMessageDto> result = service.conversation(APPOINTMENT_ID, doctorUser);

        assertThat(result).extracting(ChatMessageDto::content).containsExactly("I have a headache", "Since when?");
        assertThat(result).extracting(ChatMessageDto::role).containsExactly(ChatRole.USER, ChatRole.ASSISTANT);
        verifyNoInteractions(llmClient);
    }

    @Test
    void anotherDoctorGetsAccessDenied() {
        givenMessages(message(1L, ChatRole.USER, "I have a headache", false));

        assertThatThrownBy(() -> service.conversation(APPOINTMENT_ID, otherDoctorUser))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.summary(APPOINTMENT_ID, otherDoctorUser))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(chatMessageRepository, llmClient);
    }

    @Test
    void patientOfTheAppointmentGetsAccessDenied() {
        // The controller already allows only DOCTOR; the service check alone also refuses the patient.
        assertThatThrownBy(() -> service.conversation(APPOINTMENT_ID, patient))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.summary(APPOINTMENT_ID, patient))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(chatMessageRepository, llmClient);
    }

    @Test
    void cancelledAppointmentGetsAccessDenied() {
        appointment.setStatus(AppointmentStatus.CANCELLED);

        assertThatThrownBy(() -> service.conversation(APPOINTMENT_ID, doctorUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("cancelled");
        assertThatThrownBy(() -> service.summary(APPOINTMENT_ID, doctorUser))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(chatMessageRepository, llmClient);
    }

    @Test
    void completedAppointmentIsStillAccessible() {
        appointment.setStatus(AppointmentStatus.COMPLETED);
        givenMessages(message(1L, ChatRole.USER, "I have a headache", false));

        assertThat(service.conversation(APPOINTMENT_ID, doctorUser)).hasSize(1);
    }

    @Test
    void unknownAppointmentThrowsNotFound() {
        when(appointmentRepository.findWithPatientById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.conversation(99L, doctorUser))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.summary(99L, doctorUser))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------- summary ----------

    @Test
    void summaryIsParsedAndValidated() {
        givenMessages(
                message(1L, ChatRole.USER, "My head hurts for 3 days", false),
                message(2L, ChatRole.ASSISTANT, "I recommend Neurology.", false));
        when(llmClient.complete(anyList())).thenReturn(VALID_REPLY);

        AiSummaryDto result = service.summary(APPOINTMENT_ID, doctorUser);

        assertThat(result.severity()).isEqualTo(AiSeverity.MEDIUM);
        // Blank symptoms are dropped.
        assertThat(result.symptoms()).containsExactly("Headache for 3 days, moderate", "Nausea");
        assertThat(result.summary()).contains("moderate headache");
        assertThat(result.messageCount()).isEqualTo(2);
        assertThat(result.generatedAt()).isEqualTo(NOW);
    }

    @Test
    void promptAsksForNoDiagnosisAndContainsTheConversationAsData() {
        givenMessages(message(1L, ChatRole.USER, "My head hurts for 3 days", false));
        when(llmClient.complete(anyList())).thenReturn(VALID_REPLY);

        service.summary(APPOINTMENT_ID, doctorUser);

        verify(llmClient).complete(promptCaptor.capture());
        List<LlmClient.Message> prompt = promptCaptor.getValue();
        assertThat(prompt).hasSize(2);
        assertThat(prompt.get(0).role()).isEqualTo("system");
        assertThat(prompt.get(0).content()).contains("Do NOT give a diagnosis").contains("treatment").contains("JSON");
        assertThat(prompt.get(1).role()).isEqualTo("user");
        assertThat(prompt.get(1).content()).contains("Patient: My head hurts for 3 days");
    }

    @Test
    void urgentMessageInTheConversationForcesUrgentSeverity() {
        givenMessages(
                message(1L, ChatRole.USER, "Strong chest pain", false),
                message(2L, ChatRole.ASSISTANT, "Call 112 now.", true));
        // The model says LOW, but the assistant told the patient to call 112.
        when(llmClient.complete(anyList())).thenReturn("""
                {"severity": "LOW", "symptoms": ["Chest pain"], "summary": "Mild discomfort."}
                """);

        AiSummaryDto result = service.summary(APPOINTMENT_ID, doctorUser);

        assertThat(result.severity()).isEqualTo(AiSeverity.URGENT);
    }

    @Test
    void patientWithoutMessagesGetsAnEmptySummaryWithoutCallingTheModel() {
        givenMessages();

        AiSummaryDto result = service.summary(APPOINTMENT_ID, doctorUser);

        assertThat(result.severity()).isNull();
        assertThat(result.symptoms()).isEmpty();
        assertThat(result.summary()).isEqualTo("The patient has not used the AI assistant");
        assertThat(result.messageCount()).isZero();
        verify(llmClient, never()).complete(anyList());
    }

    @Test
    void invalidJsonFromTheModelGivesAClearError() {
        givenMessages(message(1L, ChatRole.USER, "My head hurts", false));
        when(llmClient.complete(anyList())).thenReturn("Sorry, here is the summary: the patient has a headache");

        assertThatThrownBy(() -> service.summary(APPOINTMENT_ID, doctorUser))
                .isInstanceOf(AiUnavailableException.class)
                .hasMessageContaining("invalid summary");
    }

    @Test
    void unknownSeverityFromTheModelGivesAClearError() {
        givenMessages(message(1L, ChatRole.USER, "My head hurts", false));
        when(llmClient.complete(anyList())).thenReturn("""
                {"severity": "CRITICAL", "symptoms": [], "summary": "Headache."}
                """);

        assertThatThrownBy(() -> service.summary(APPOINTMENT_ID, doctorUser))
                .isInstanceOf(AiUnavailableException.class)
                .hasMessageContaining("invalid summary");
    }

    @Test
    void missingSummaryTextFromTheModelGivesAClearError() {
        givenMessages(message(1L, ChatRole.USER, "My head hurts", false));
        when(llmClient.complete(anyList())).thenReturn("{\"severity\": \"LOW\", \"symptoms\": [\"Headache\"]}");

        assertThatThrownBy(() -> service.summary(APPOINTMENT_ID, doctorUser))
                .isInstanceOf(AiUnavailableException.class);
    }

    @Test
    void emptyReplyFromTheModelGivesAClearError() {
        givenMessages(message(1L, ChatRole.USER, "My head hurts", false));
        when(llmClient.complete(anyList())).thenReturn("  ");

        assertThatThrownBy(() -> service.summary(APPOINTMENT_ID, doctorUser))
                .isInstanceOf(AiUnavailableException.class);
    }

    @Test
    void modelNotConfiguredErrorIsPassedOn() {
        givenMessages(message(1L, ChatRole.USER, "My head hurts", false));
        when(llmClient.complete(anyList()))
                .thenThrow(new AiUnavailableException("The AI assistant is not configured (missing API key)."));

        assertThatThrownBy(() -> service.summary(APPOINTMENT_ID, doctorUser))
                .isInstanceOf(AiUnavailableException.class)
                .hasMessageContaining("not configured");
    }

    // ---------- the conversation is never modified ----------

    @Test
    void conversationIsUnchangedAfterBothCalls() {
        ChatMessage first = message(1L, ChatRole.USER, "My head hurts for 3 days", false);
        ChatMessage second = message(2L, ChatRole.ASSISTANT, "I recommend Neurology.", false);
        givenMessages(first, second);
        when(llmClient.complete(anyList())).thenReturn(VALID_REPLY);

        service.conversation(APPOINTMENT_ID, doctorUser);
        service.summary(APPOINTMENT_ID, doctorUser);

        // Only reads: no save, saveAll, delete or count (the daily limit) on the chat repository.
        verify(chatMessageRepository, times(2)).findByUserIdOrderByCreatedAtAscIdAsc(7L);
        verifyNoMoreInteractions(chatMessageRepository);
        assertThat(first.getContent()).isEqualTo("My head hurts for 3 days");
        assertThat(second.getContent()).isEqualTo("I recommend Neurology.");
        assertThat(second.isUrgent()).isFalse();
    }

    // ---------- helpers ----------

    private void givenMessages(ChatMessage... messages) {
        when(chatMessageRepository.findByUserIdOrderByCreatedAtAscIdAsc(patient.getId()))
                .thenReturn(new ArrayList<>(List.of(messages)));
    }

    private ChatMessage message(Long id, ChatRole role, String content, boolean urgent) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setUser(patient);
        message.setRole(role);
        message.setContent(content);
        message.setUrgent(urgent);
        message.setCreatedAt(NOW.minusHours(10).plusMinutes(id));
        return message;
    }

    private static User user(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        return user;
    }
}
