package com.clinic.backend.controller;

import com.clinic.backend.repository.DoctorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Integration test of GET /api/recommendations/doctors with the doctors and schedules from DataSeeder.
@SpringBootTest
@AutoConfigureMockMvc
class RecommendationApiTest {

    private static final RequestPostProcessor PATIENT = httpBasic("pacient@clinic.ro", "Pacient123!");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DoctorRepository doctorRepository;

    @Test
    void anonymousGets401() throws Exception {
        mockMvc.perform(get("/api/recommendations/doctors").param("specialtyId", "1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsDoctorsOfTheSpecialtyWithFreeSlots() throws Exception {
        // A specialty that has at least one seeded doctor.
        Long specialtyId = doctorRepository.findAll(Sort.by("id")).get(0).getSpecialty().getId();

        mockMvc.perform(get("/api/recommendations/doctors")
                        .param("specialtyId", specialtyId.toString())
                        .with(PATIENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].doctor.specialtyId", everyItem(is(specialtyId.intValue()))))
                .andExpect(jsonPath("$.length()", lessThanOrEqualTo(3)))
                .andExpect(jsonPath("$[0].freeSlots[0].startTime").isNotEmpty());
    }

    @Test
    void unknownSpecialtyGives404() throws Exception {
        mockMvc.perform(get("/api/recommendations/doctors").param("specialtyId", "999999").with(PATIENT))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void missingSpecialtyIdGives400() throws Exception {
        mockMvc.perform(get("/api/recommendations/doctors").with(PATIENT))
                .andExpect(status().isBadRequest());
    }
}
