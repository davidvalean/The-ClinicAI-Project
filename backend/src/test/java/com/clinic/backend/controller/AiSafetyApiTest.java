package com.clinic.backend.controller;

import com.clinic.backend.entity.ChatMessage;
import com.clinic.backend.entity.ChatRole;
import com.clinic.backend.entity.User;
import com.clinic.backend.repository.ChatMessageRepository;
import com.clinic.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.stream.IntStream;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Integration test of the AI safety checks through POST /api/ai/chat.
// The test configuration has no AI key, so any call that reaches the model fails with 503:
// a 200 answer therefore proves the model was not called.
// @Transactional rolls back the saved chat messages after each test.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AiSafetyApiTest {

    private static final String PATIENT_EMAIL = "pacient@clinic.ro";
    private static final RequestPostProcessor PATIENT = httpBasic(PATIENT_EMAIL, "Pacient123!");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    private static String body(String message) {
        return "{\"message\":\"" + message + "\"}";
    }

    @Test
    void emergencyMessageIsAnsweredByTheBackendWithoutTheModel() throws Exception {
        mockMvc.perform(post("/api/ai/chat").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Am o durere puternica in piept")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ASSISTANT"))
                .andExpect(jsonPath("$.urgent").value(true))
                .andExpect(jsonPath("$.recommendedSpecialtyId").doesNotExist())
                .andExpect(jsonPath("$.content").value(org.hamcrest.Matchers.containsString("112")));

        mockMvc.perform(get("/api/ai/history").with(PATIENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[-1].urgent").value(true))
                .andExpect(jsonPath("$[-2].content").value("Am o durere puternica in piept"));
    }

    @Test
    void twentyFirstMessageOfTheDayGets429() throws Exception {
        User patient = userRepository.findByEmail(PATIENT_EMAIL).orElseThrow();
        LocalDateTime now = LocalDateTime.now();
        chatMessageRepository.saveAll(IntStream.range(0, 20)
                .mapToObj(i -> userMessage(patient, "Message " + i, now.minusSeconds(i)))
                .toList());

        mockMvc.perform(post("/api/ai/chat").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Ma doare genunchiul")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("20 messages per day")));
    }

    @Test
    void messagesFromYesterdayDoNotCount() throws Exception {
        User patient = userRepository.findByEmail(PATIENT_EMAIL).orElseThrow();
        LocalDateTime yesterday = LocalDateTime.now().minusDays(1);
        chatMessageRepository.saveAll(IntStream.range(0, 20)
                .mapToObj(i -> userMessage(patient, "Old message " + i, yesterday))
                .toList());

        // Not blocked by the limit: the request reaches the model, which is not configured in tests (503).
        mockMvc.perform(post("/api/ai/chat").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Ma doare genunchiul")))
                .andExpect(status().isServiceUnavailable());
    }

    private static ChatMessage userMessage(User user, String content, LocalDateTime createdAt) {
        ChatMessage message = new ChatMessage();
        message.setUser(user);
        message.setRole(ChatRole.USER);
        message.setContent(content);
        message.setCreatedAt(createdAt);
        return message;
    }
}
