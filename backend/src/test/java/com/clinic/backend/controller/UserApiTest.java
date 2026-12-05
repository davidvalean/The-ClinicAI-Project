package com.clinic.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Integration test of GET /api/users/me with the accounts created by DataSeeder.
@SpringBootTest
@AutoConfigureMockMvc
class UserApiTest {

    private static final RequestPostProcessor PATIENT = httpBasic("pacient@clinic.ro", "Pacient123!");
    private static final RequestPostProcessor DOCTOR = httpBasic("andrei.popescu@clinic.ro", "Doctor123!");
    private static final RequestPostProcessor ADMIN = httpBasic("admin@clinic.ro", "Admin123!");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anonymousGets401() throws Exception {
        mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void patientSeesOwnDataWithoutPassword() throws Exception {
        mockMvc.perform(get("/api/users/me").with(PATIENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("pacient@clinic.ro"))
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.doctorId").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void doctorGetsDoctorId() throws Exception {
        mockMvc.perform(get("/api/users/me").with(DOCTOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("DOCTOR"))
                .andExpect(jsonPath("$.doctorId").isNumber());
    }

    @Test
    void adminSeesAdminRole() throws Exception {
        mockMvc.perform(get("/api/users/me").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }
}
