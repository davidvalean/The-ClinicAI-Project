package com.clinic.backend.controller;

import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.SpecialtyRepository;
import com.clinic.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Account rules: patients and doctors must be at least 18, doctors have a gender (for the avatar),
// an email can be used by only one account (case-insensitive), and the full birth date is admin-only.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountRulesApiTest {

    private static final RequestPostProcessor ADMIN =
            SecurityMockMvcRequestPostProcessors.httpBasic("admin@clinic.ro", "Admin123!");
    private static final RequestPostProcessor PATIENT =
            SecurityMockMvcRequestPostProcessors.httpBasic("pacient@clinic.ro", "Pacient123!");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private SpecialtyRepository specialtyRepository;

    private static String registerJson(String email, LocalDate birthDate) {
        return """
                {"firstName":"Ana","lastName":"Pop","email":"%s","password":"Secret123!","birthDate":"%s"}
                """.formatted(email, birthDate);
    }

    private String doctorJson(String email, String gender, LocalDate birthDate) {
        Long specialtyId = specialtyRepository.findAll().stream().map(Specialty::getId).findFirst().orElseThrow();
        String genderField = gender == null ? "" : "\"gender\":\"%s\",".formatted(gender);
        return """
                {"firstName":"Ioana","lastName":"Test","email":"%s","password":"Parola123!",%s
                 "birthDate":"%s","specialtyId":%d,"schedule":[]}
                """.formatted(email, genderField, birthDate, specialtyId);
    }

    // ---------- 18+ at registration ----------

    @Test
    void adultCanRegisterAndTheBirthDateIsSaved() throws Exception {
        LocalDate birthDate = LocalDate.now().minusYears(30);

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("adult@test.local", birthDate)))
                .andExpect(status().isOk());

        assertThat(userRepository.findByEmail("adult@test.local").orElseThrow().getBirthDate()).isEqualTo(birthDate);
    }

    @Test
    void minorCannotRegister() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("minor@test.local", LocalDate.now().minusYears(17))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You must be at least 18 years old"));

        assertThat(userRepository.findByEmail("minor@test.local")).isEmpty();
    }

    @Test
    void birthDateIsRequiredAtRegistration() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Pop\",\"email\":\"nobirth@test.local\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- one account per email ----------

    @Test
    void emailIsUniqueRegardlessOfCase() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("PACIENT@Clinic.ro", LocalDate.of(1990, 1, 1))))
                .andExpect(status().isConflict());

        // A doctor cannot reuse a patient's email either, even with different letter case.
        mockMvc.perform(post("/api/doctors").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(doctorJson("Pacient@CLINIC.ro", "FEMALE", LocalDate.of(1980, 1, 1))))
                .andExpect(status().isConflict());
    }

    @Test
    void doctorEmailIsSavedInLowerCase() throws Exception {
        mockMvc.perform(post("/api/doctors").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(doctorJson("Ioana.Test@Clinic.RO", "FEMALE", LocalDate.of(1980, 1, 1))))
                .andExpect(status().isCreated());

        assertThat(userRepository.findByEmail("ioana.test@clinic.ro")).isPresent();
    }

    // ---------- doctor: gender and 18+ ----------

    @Test
    void doctorNeedsAGender() throws Exception {
        mockMvc.perform(post("/api/doctors").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(doctorJson("nogender@clinic.ro", null, LocalDate.of(1980, 1, 1))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void doctorMustBeAnAdult() throws Exception {
        mockMvc.perform(post("/api/doctors").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(doctorJson("young@clinic.ro", "MALE", LocalDate.now().minusYears(16))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You must be at least 18 years old"));
    }

    @Test
    void createdDoctorShowsGenderAndAgeButNotTheBirthDate() throws Exception {
        LocalDate birthDate = LocalDate.now().minusYears(42);

        mockMvc.perform(post("/api/doctors").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(doctorJson("newdoc@clinic.ro", "FEMALE", birthDate)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gender").value("FEMALE"))
                .andExpect(jsonPath("$.age").value(42))
                .andExpect(jsonPath("$.birthDate").doesNotExist());
    }

    // ---------- admin-only form data ----------

    @Test
    void onlyAdminSeesTheFullBirthDate() throws Exception {
        Doctor doctor = doctorRepository.findAll().get(0);
        String url = "/api/doctors/" + doctor.getId() + "/admin";

        mockMvc.perform(get(url).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.birthDate").value(doctor.getUser().getBirthDate().toString()))
                .andExpect(jsonPath("$.gender").value(doctor.getGender().name()))
                .andExpect(jsonPath("$.schedule", notNullValue()));

        mockMvc.perform(get(url).with(PATIENT)).andExpect(status().isForbidden());
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
    }

    // ---------- seeded data ----------

    @Test
    void everySeededDoctorHasAGenderAndAnAdultAge() throws Exception {
        mockMvc.perform(get("/api/doctors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].gender", everyItem(in(new String[]{"MALE", "FEMALE"}))))
                .andExpect(jsonPath("$[*].age", everyItem(greaterThanOrEqualTo(18))));

        assertThat(userRepository.findAll()).allSatisfy(user -> assertThat(user.getBirthDate()).isNotNull());
    }
}
