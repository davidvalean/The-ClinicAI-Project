package com.clinic.backend.service;

import com.clinic.backend.config.AiProperties;
import com.clinic.backend.dto.AiTriageResult;
import com.clinic.backend.dto.ChatMessageDto;
import com.clinic.backend.entity.ChatMessage;
import com.clinic.backend.entity.ChatRole;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.AiUnavailableException;
import com.clinic.backend.repository.ChatMessageRepository;
import com.clinic.backend.repository.SpecialtyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiService {

    private static final String FALLBACK_MESSAGE =
            "I could not fully understand your situation. Please describe your symptoms in more detail "
                    + "(what you feel, since when and how strong it is).";

    private final LlmClient llmClient;
    private final ChatMessageRepository chatMessageRepository;
    private final SpecialtyRepository specialtyRepository;
    private final AiProperties properties;
    private final Clock clock;

    // Not injected: a plain mapper is enough to read the model's small JSON reply.
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    // Not @Transactional on purpose: no database transaction stays open while waiting for the model.
    // If the model call fails, nothing is saved, so the patient can simply try again.
    public ChatMessageDto chat(String userText, User user) {
        String text = userText.trim();
        Map<Long, Specialty> specialties = specialtyRepository.findAll().stream()
                .collect(Collectors.toMap(Specialty::getId, Function.identity()));

        List<LlmClient.Message> prompt = buildPrompt(text, user, specialties.values());
        AiTriageResult result = parse(llmClient.complete(prompt));

        // The model may invent an id that does not exist: in that case no specialty is recommended.
        Specialty recommended = result.recommendedSpecialtyId() != null
                ? specialties.get(result.recommendedSpecialtyId())
                : null;
        boolean urgent = Boolean.TRUE.equals(result.urgent());
        String reply = result.message() == null || result.message().isBlank()
                ? FALLBACK_MESSAGE
                : truncate(result.message().trim());

        LocalDateTime now = LocalDateTime.now(clock);
        ChatMessage userMessage = message(user, ChatRole.USER, text, null, false, now);
        // An urgent case gets no specialty: the patient must call 112, not book an appointment.
        ChatMessage assistantMessage = message(user, ChatRole.ASSISTANT, reply,
                urgent ? null : recommended, urgent, now.plusNanos(1_000));
        chatMessageRepository.saveAll(List.of(userMessage, assistantMessage));

        return ChatMessageDto.from(assistantMessage);
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> history(User user) {
        return chatMessageRepository.findByUserIdOrderByCreatedAtAscIdAsc(user.getId()).stream()
                .map(ChatMessageDto::from)
                .toList();
    }

    // ---------- helpers ----------

    // System prompt + the last few messages of the conversation + the new message.
    private List<LlmClient.Message> buildPrompt(String text, User user, Collection<Specialty> specialties) {
        List<LlmClient.Message> messages = new ArrayList<>();
        messages.add(LlmClient.Message.system(systemPrompt(specialties)));

        if (properties.historySize() > 0) {
            List<ChatMessage> recent = new ArrayList<>(chatMessageRepository.findRecent(
                    user.getId(), PageRequest.of(0, properties.historySize())));
            // The query returns newest first; the model needs the conversation in chronological order.
            recent.sort(Comparator.comparing(ChatMessage::getCreatedAt).thenComparing(ChatMessage::getId));
            for (ChatMessage previous : recent) {
                messages.add(previous.getRole() == ChatRole.USER
                        ? LlmClient.Message.user(previous.getContent())
                        : LlmClient.Message.assistant(previous.getContent()));
            }
        }

        messages.add(LlmClient.Message.user(text));
        return messages;
    }

    // The specialty list comes from the database, so a specialty added by the admin is
    // known to the assistant right away.
    String systemPrompt(Collection<Specialty> specialties) {
        String specialtyList = specialties.stream()
                .sorted(Comparator.comparing(Specialty::getId))
                .map(s -> "- id " + s.getId() + ": " + s.getName()
                        + (s.getDescription() != null && !s.getDescription().isBlank() ? " (" + s.getDescription() + ")" : ""))
                .collect(Collectors.joining("\n"));

        return """
                You are the virtual triage assistant of a medical clinic. Be polite and brief.

                LANGUAGE: always write the "message" field in English, even if the patient writes in another language.
                The specialty names below may be in Romanian; when you mention one in your message, use its English name.

                Your role:
                - Listen to the patient's symptoms and direct them to the right specialty from the list below.
                - Do NOT give a diagnosis, do NOT name a disease as certain and do NOT recommend medicines or doses.
                - If the information is not enough, ask one short clarifying question and do not recommend a specialty yet.
                - Only answer questions about health and the clinic. Otherwise, politely say you can only help with medical guidance.
                - Remind the patient that your recommendation does not replace a consultation with a doctor.

                EMERGENCIES: if the patient describes chest pain, difficulty breathing, loss of consciousness,
                heavy bleeding, signs of a stroke (drooping face, weakness on one side of the body, slurred speech)
                or thoughts of harming themselves, set "urgent" to true, tell them to call 112 IMMEDIATELY
                and do not recommend any specialty.

                Specialties available at the clinic (use ONLY these ids):
                %s

                ALWAYS reply with ONLY a JSON object, with no other text, in exactly this format:
                {"message": "text for the patient", "recommendedSpecialtyId": <id from the list or null>, "urgent": <true or false>}
                """.formatted(specialtyList.isEmpty() ? "(no specialties defined)" : specialtyList);
    }

    private AiTriageResult parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AiUnavailableException("The AI assistant sent an empty reply. Please try again.");
        }
        try {
            return jsonMapper.readValue(raw, AiTriageResult.class);
        } catch (JacksonException ex) {
            log.warn("Could not parse the model reply as JSON: {}", raw);
            throw new AiUnavailableException("The AI assistant sent an invalid reply. Please try again.");
        }
    }

    private static String truncate(String text) {
        return text.length() <= ChatMessage.MAX_CONTENT_LENGTH
                ? text
                : text.substring(0, ChatMessage.MAX_CONTENT_LENGTH);
    }

    private static ChatMessage message(User user, ChatRole role, String content, Specialty specialty,
                                       boolean urgent, LocalDateTime createdAt) {
        ChatMessage message = new ChatMessage();
        message.setUser(user);
        message.setRole(role);
        message.setContent(content);
        message.setRecommendedSpecialty(specialty);
        message.setUrgent(urgent);
        message.setCreatedAt(createdAt);
        return message;
    }
}
