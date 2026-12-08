package com.clinic.backend.controller;

import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.repository.AppointmentRepository;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Integration test of the review endpoints, with the doctors and demo reviews from DataSeeder:
// doctor 1 (lowest id) has 3 reviews (5, 4, 4), doctor 2 has 4 (5, 5, 4, 5), doctor 3 has 2 (5, 3).
// @Transactional rolls back the appointments and reviews created by each test.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReviewApiTest {

    private static final RequestPostProcessor PATIENT = httpBasic("pacient@clinic.ro", "Pacient123!");
    private static final RequestPostProcessor DOCTOR = httpBasic("andrei.popescu@clinic.ro", "Doctor123!");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private AppointmentRepository appointmentRepository;
    @Autowired
    private UserRepository userRepository;

    // ---------- POST /api/reviews ----------

    @Test
    void patientReviewsOwnCompletedAppointmentOnce() throws Exception {
        Long id = appointment("pacient@clinic.ro", seededDoctor(3), AppointmentStatus.COMPLETED, 6, 0).getId();

        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(id, 4, "  Very clear explanations.  ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(4))
                .andExpect(jsonPath("$.comment").value("Very clear explanations."))
                .andExpect(jsonPath("$.patientName").value("Pacient T."));

        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(id, 5, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("This appointment has already been reviewed"));
    }

    @Test
    void scheduledOrCancelledAppointmentCannotBeReviewed() throws Exception {
        Long scheduled = appointment("pacient@clinic.ro", seededDoctor(3), AppointmentStatus.SCHEDULED, 6, 0).getId();
        Long cancelled = appointment("pacient@clinic.ro", seededDoctor(3), AppointmentStatus.CANCELLED, 6, 30).getId();

        for (Long id : List.of(scheduled, cancelled)) {
            mockMvc.perform(post("/api/reviews").with(PATIENT)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body(id, 5, null)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message", containsString("Only completed appointments can be reviewed")));
        }
    }

    @Test
    void appointmentOfAnotherPatientCannotBeReviewed() throws Exception {
        Long id = appointment("ana.pavel@clinic.ro", seededDoctor(3), AppointmentStatus.COMPLETED, 6, 0).getId();

        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(id, 5, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("You can only review your own appointments"));
    }

    @Test
    void missingAppointmentGives404() throws Exception {
        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(999999L, 5, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void ratingOutsideOneToFiveIsRejected() throws Exception {
        Long id = appointment("pacient@clinic.ro", seededDoctor(3), AppointmentStatus.COMPLETED, 6, 0).getId();

        for (int rating : new int[]{0, 6}) {
            mockMvc.perform(post("/api/reviews").with(PATIENT)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body(id, rating, null)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value("rating: Rating must be between 1 and 5"));
        }

        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appointmentId\":" + id + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("rating: Rating is required"));
    }

    @Test
    void commentLongerThan1000CharactersIsRejectedAfterTrimming() throws Exception {
        Long id = appointment("pacient@clinic.ro", seededDoctor(3), AppointmentStatus.COMPLETED, 6, 0).getId();

        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(id, 5, "x".repeat(1001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("comment: Comment must be at most 1000 characters"));

        // Exactly 1000 characters once the surrounding spaces are removed.
        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(id, 5, "   " + "x".repeat(1000) + "   ")))
                .andExpect(status().isCreated());
    }

    @Test
    void onlyPatientsCanReview() throws Exception {
        Long id = appointment("pacient@clinic.ro", seededDoctor(1), AppointmentStatus.COMPLETED, 6, 0).getId();

        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(id, 5, null)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/reviews").with(DOCTOR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(id, 5, null)))
                .andExpect(status().isForbidden());
    }

    // ---------- GET /api/appointments/me ----------

    @Test
    void myAppointmentsSayWhichOnesAreReviewed() throws Exception {
        Long reviewed = appointment("pacient@clinic.ro", seededDoctor(3), AppointmentStatus.COMPLETED, 6, 0).getId();
        Long notReviewed = appointment("pacient@clinic.ro", seededDoctor(3), AppointmentStatus.COMPLETED, 6, 30).getId();

        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(reviewed, 5, null)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/appointments/me").with(PATIENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + reviewed + ")].reviewed", contains(true)))
                .andExpect(jsonPath("$[?(@.id == " + notReviewed + ")].reviewed", contains(false)));
    }

    // ---------- GET /api/doctors/{id}/reviews ----------

    @Test
    void publicReviewListShowsOnlyFirstNameAndInitialNewestFirst() throws Exception {
        String json = mockMvc.perform(get("/api/doctors/" + seededDoctor(3).getId() + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.page").value(0))
                // George Enache reviewed 4 days ago, Ana Pavel 7 days ago.
                .andExpect(jsonPath("$.content[0].patientName").value("George E."))
                .andExpect(jsonPath("$.content[0].rating").value(3))
                .andExpect(jsonPath("$.content[1].patientName").value("Ana P."))
                .andExpect(jsonPath("$.content[1].createdAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        // No email, no last name, no patient id.
        assertThat(json).doesNotContain("@", "email", "Pavel", "Enache", "patientId");
    }

    @Test
    void reviewListIsPaginated() throws Exception {
        mockMvc.perform(get("/api/doctors/" + seededDoctor(2).getId() + "/reviews")
                        .param("page", "1").param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void seededDoctorWithTwelveReviewsNeedsTwoPages() throws Exception {
        Long id = seededDoctor(6).getId();
        mockMvc.perform(get("/api/doctors/" + id + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.totalElements").value(12))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(get("/api/doctors/" + id + "/reviews").param("page", "1"))
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void seededRatingsCoverEveryCase() throws Exception {
        // 12 reviews -> 55 / 12 = 4.58 -> 4.6
        mockMvc.perform(get("/api/doctors/" + seededDoctor(6).getId()))
                .andExpect(jsonPath("$.averageRating").value(4.6))
                .andExpect(jsonPath("$.reviewCount").value(12));
        // One review: counted, but no average yet.
        mockMvc.perform(get("/api/doctors/" + seededDoctor(9).getId()))
                .andExpect(jsonPath("$.averageRating").value(nullValue()))
                .andExpect(jsonPath("$.reviewCount").value(1));
        // No reviews at all.
        mockMvc.perform(get("/api/doctors/" + seededDoctor(12).getId()))
                .andExpect(jsonPath("$.averageRating").value(nullValue()))
                .andExpect(jsonPath("$.reviewCount").value(0));
    }

    @Test
    void reviewsOfUnknownDoctorGive404() throws Exception {
        mockMvc.perform(get("/api/doctors/999999/reviews"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---------- averageRating and reviewCount on the doctor ----------

    @Test
    void averageIsShownFromThreeReviewsRoundedToOneDecimal() throws Exception {
        // 5, 4, 4 -> 4.33 -> 4.3
        mockMvc.perform(get("/api/doctors/" + seededDoctor(1).getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(4.3))
                .andExpect(jsonPath("$.reviewCount").value(3));

        // 5, 5, 4, 5 -> 4.75 -> 4.8, also in the list
        Doctor second = seededDoctor(2);
        mockMvc.perform(get("/api/doctors").param("specialtyId", second.getSpecialty().getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + second.getId() + ")].averageRating", contains(4.8)))
                .andExpect(jsonPath("$[?(@.id == " + second.getId() + ")].reviewCount", contains(4)));
    }

    @Test
    void averageIsNullBelowThreeReviewsAndAppearsWithTheThird() throws Exception {
        Doctor third = seededDoctor(3);
        mockMvc.perform(get("/api/doctors/" + third.getId()))
                .andExpect(jsonPath("$.averageRating").value(nullValue()))
                .andExpect(jsonPath("$.reviewCount").value(2));

        Long id = appointment("pacient@clinic.ro", third, AppointmentStatus.COMPLETED, 6, 0).getId();
        mockMvc.perform(post("/api/reviews").with(PATIENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(id, 1, null)))
                .andExpect(status().isCreated());

        // 5, 3, 1 -> 3.0
        mockMvc.perform(get("/api/doctors/" + third.getId()))
                .andExpect(jsonPath("$.averageRating").value(3.0))
                .andExpect(jsonPath("$.reviewCount").value(3));
    }

    // ---------- recommendations ----------

    @Test
    void recommendationsPutTheBestRatedDoctorFirst() throws Exception {
        // Doctors 1 and 2 share a specialty; doctor 2 (4.8) is ranked above doctor 1 (4.3).
        Doctor first = seededDoctor(1);
        Doctor second = seededDoctor(2);
        assertThat(first.getSpecialty().getId()).isEqualTo(second.getSpecialty().getId());

        String json = mockMvc.perform(get("/api/recommendations/doctors").with(PATIENT)
                        .param("specialtyId", first.getSpecialty().getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].doctor.id").value(second.getId()))
                .andExpect(jsonPath("$[0].doctor.averageRating").value(4.8))
                .andReturn().getResponse().getContentAsString();

        // Doctor 1 may be missing when another test class has replaced its schedule with one that has
        // no free slot this week; when present, it comes right after doctor 2 (rated before unrated).
        List<Integer> ids = JsonPath.read(json, "$[*].doctor.id");
        if (ids.contains(first.getId().intValue())) {
            assertThat(ids.get(1)).isEqualTo(first.getId().intValue());
            assertThat((Double) JsonPath.read(json, "$[1].doctor.averageRating")).isEqualTo(4.3);
        }
    }

    // n-th seeded doctor (1 = lowest id); the seeded specialty is loaded too.
    private Doctor seededDoctor(int n) {
        Long id = doctorRepository.findAll(Sort.by("id")).get(n - 1).getId();
        return doctorRepository.findWithDetailsById(id).orElseThrow();
    }

    // An appointment 30 days ago at an hour outside every seeded slot, created only for the test.
    private Appointment appointment(String patientEmail, Doctor doctor, AppointmentStatus status, int hour, int minute) {
        LocalDateTime start = LocalDate.now().minusDays(30).atTime(hour, minute);
        Appointment appointment = new Appointment();
        appointment.setPatient(userRepository.findByEmail(patientEmail).orElseThrow());
        appointment.setDoctor(doctor);
        appointment.setStartTime(start);
        appointment.setEndTime(start.plus(Appointment.DURATION));
        appointment.setStatus(status);
        appointment.setCreatedAt(LocalDateTime.now());
        return appointmentRepository.save(appointment);
    }

    private static String body(Long appointmentId, int rating, String comment) {
        String commentJson = comment == null ? "null" : "\"" + comment + "\"";
        return "{\"appointmentId\":%d,\"rating\":%d,\"comment\":%s}".formatted(appointmentId, rating, commentJson);
    }
}
