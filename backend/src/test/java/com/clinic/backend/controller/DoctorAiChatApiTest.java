package com.clinic.backend.controller;

import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.ChatMessage;
import com.clinic.backend.entity.ChatRole;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.User;
import com.clinic.backend.repository.AppointmentRepository;
import com.clinic.backend.repository.ChatMessageRepository;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Integration test of GET /api/appointments/{id}/ai-chat and POST /api/appointments/{id}/ai-summary.
// The test configuration has no AI key, so the summary of a non-empty conversation answers 503
// ("not configured") while the read-only conversation still works.
// @Transactional rolls back the appointments and chat messages created here after each test.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DoctorAiChatApiTest {

    private static final String PATIENT_EMAIL = "pacient@clinic.ro";
    private static final String DOCTOR_EMAIL = "andrei.popescu@clinic.ro";
    private static final String OTHER_DOCTOR_EMAIL = "elena.ionescu@clinic.ro";

    private static final RequestPostProcessor DOCTOR = httpBasic(DOCTOR_EMAIL, "Doctor123!");
    private static final RequestPostProcessor OTHER_DOCTOR = httpBasic(OTHER_DOCTOR_EMAIL, "Doctor123!");
    private static final RequestPostProcessor PATIENT = httpBasic(PATIENT_EMAIL, "Pacient123!");
    private static final RequestPostProcessor ADMIN = httpBasic("admin@clinic.ro", "Admin123!");

    // Far in the future, so it never collides with the appointments created by DataSeeder.
    private static final LocalDateTime START = LocalDateTime.of(2031, 3, 4, 8, 0);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    private User patient;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        patient = userRepository.findByEmail(PATIENT_EMAIL).orElseThrow();
        User doctorUser = userRepository.findByEmail(DOCTOR_EMAIL).orElseThrow();
        doctor = doctorRepository.findByUserId(doctorUser.getId()).orElseThrow();
    }

    @Test
    void doctorOfTheAppointmentReadsTheConversationOldestFirst() throws Exception {
        givenConversation(patient);
        Long id = appointment(patient, AppointmentStatus.SCHEDULED, 0).getId();

        mockMvc.perform(get("/api/appointments/" + id + "/ai-chat").with(DOCTOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].role").value("USER"))
                .andExpect(jsonPath("$[0].content").value("I have had a headache for 3 days"))
                .andExpect(jsonPath("$[3].urgent").value(true));
    }

    @Test
    void anotherDoctorGets403() throws Exception {
        givenConversation(patient);
        Long id = appointment(patient, AppointmentStatus.SCHEDULED, 0).getId();

        mockMvc.perform(get("/api/appointments/" + id + "/ai-chat").with(OTHER_DOCTOR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").exists());
        mockMvc.perform(post("/api/appointments/" + id + "/ai-summary").with(OTHER_DOCTOR))
                .andExpect(status().isForbidden());
    }

    @Test
    void patientAndAdminGet403() throws Exception {
        givenConversation(patient);
        Long id = appointment(patient, AppointmentStatus.SCHEDULED, 0).getId();

        for (RequestPostProcessor user : List.of(PATIENT, ADMIN)) {
            mockMvc.perform(get("/api/appointments/" + id + "/ai-chat").with(user))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
            mockMvc.perform(post("/api/appointments/" + id + "/ai-summary").with(user))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void cancelledAppointmentGets403() throws Exception {
        givenConversation(patient);
        Long id = appointment(patient, AppointmentStatus.CANCELLED, 0).getId();

        mockMvc.perform(get("/api/appointments/" + id + "/ai-chat").with(DOCTOR))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/appointments/" + id + "/ai-summary").with(DOCTOR))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownAppointmentGets404() throws Exception {
        mockMvc.perform(get("/api/appointments/999999/ai-chat").with(DOCTOR))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mockMvc.perform(post("/api/appointments/999999/ai-summary").with(DOCTOR))
                .andExpect(status().isNotFound());
    }

    @Test
    void withoutAiKeyTheSummaryAnswers503AndTheConversationStillWorks() throws Exception {
        givenConversation(patient);
        Long id = appointment(patient, AppointmentStatus.SCHEDULED, 0).getId();

        mockMvc.perform(post("/api/appointments/" + id + "/ai-summary").with(DOCTOR))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").value(containsString("not configured")));

        mockMvc.perform(get("/api/appointments/" + id + "/ai-chat").with(DOCTOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void patientWithoutMessagesGetsAnEmptySummaryEvenWithoutAiKey() throws Exception {
        User newPatient = newPatient();
        Long id = appointment(newPatient, AppointmentStatus.SCHEDULED, 0).getId();

        mockMvc.perform(get("/api/appointments/" + id + "/ai-chat").with(DOCTOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 200 and not 503: the model is not called when there is nothing to summarise.
        mockMvc.perform(post("/api/appointments/" + id + "/ai-summary").with(DOCTOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.severity").doesNotExist())
                .andExpect(jsonPath("$.symptoms", hasSize(0)))
                .andExpect(jsonPath("$.summary").value("The patient has not used the AI assistant"))
                .andExpect(jsonPath("$.messageCount").value(0))
                .andExpect(jsonPath("$.generatedAt").exists());
    }

    @Test
    void conversationIsUnchangedAfterBothCalls() throws Exception {
        givenConversation(patient);
        Long id = appointment(patient, AppointmentStatus.SCHEDULED, 0).getId();
        List<String> before = snapshot(patient);

        mockMvc.perform(get("/api/appointments/" + id + "/ai-chat").with(DOCTOR)).andExpect(status().isOk());
        mockMvc.perform(post("/api/appointments/" + id + "/ai-summary").with(DOCTOR));

        assertThat(snapshot(patient)).isEqualTo(before);
    }

    // ---------- helpers ----------

    private Appointment appointment(User forPatient, AppointmentStatus status, int slot) {
        LocalDateTime start = START.plusMinutes(30L * slot);
        Appointment appointment = new Appointment();
        appointment.setPatient(forPatient);
        appointment.setDoctor(doctor);
        appointment.setStartTime(start);
        appointment.setEndTime(start.plus(Appointment.DURATION));
        appointment.setStatus(status);
        appointment.setReason("Headache");
        appointment.setCreatedAt(LocalDateTime.now());
        return appointmentRepository.saveAndFlush(appointment);
    }

    private void givenConversation(User user) {
        LocalDateTime t = LocalDateTime.now().minusHours(1);
        chatMessageRepository.saveAllAndFlush(List.of(
                message(user, ChatRole.USER, "I have had a headache for 3 days", false, t),
                message(user, ChatRole.ASSISTANT, "I recommend Neurology.", false, t.plusSeconds(1)),
                message(user, ChatRole.USER, "Now I also have strong chest pain", false, t.plusSeconds(2)),
                message(user, ChatRole.ASSISTANT, "Call 112 now.", true, t.plusSeconds(3))));
    }

    private List<String> snapshot(User user) {
        return chatMessageRepository.findByUserIdOrderByCreatedAtAscIdAsc(user.getId()).stream()
                .map(m -> m.getId() + "|" + m.getRole() + "|" + m.getContent() + "|" + m.isUrgent() + "|" + m.getCreatedAt())
                .toList();
    }

    private User newPatient() {
        User user = new User();
        user.setFirstName("New");
        user.setLastName("Patient");
        user.setEmail("new.patient.ai@clinic.ro");
        user.setPasswordHash("not-used");
        user.setRole(Role.PATIENT);
        user.setCreatedAt(LocalDateTime.now());
        return userRepository.saveAndFlush(user);
    }

    private static ChatMessage message(User user, ChatRole role, String content, boolean urgent,
                                       LocalDateTime createdAt) {
        ChatMessage message = new ChatMessage();
        message.setUser(user);
        message.setRole(role);
        message.setContent(content);
        message.setUrgent(urgent);
        message.setCreatedAt(createdAt);
        return message;
    }
}
