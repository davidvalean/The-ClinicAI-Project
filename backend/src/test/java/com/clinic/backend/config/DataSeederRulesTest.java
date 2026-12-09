package com.clinic.backend.config;

import com.clinic.backend.entity.Gender;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.Period;

import static org.assertj.core.api.Assertions.assertThat;

// The rules the seeder uses to fill in older rows (no Spring context needed).
class DataSeederRulesTest {

    @Test
    void genderIsGuessedFromTheFirstName() {
        assertThat(DataSeeder.guessGender("Ioana")).isEqualTo(Gender.FEMALE);
        assertThat(DataSeeder.guessGender(" maria ")).isEqualTo(Gender.FEMALE);
        assertThat(DataSeeder.guessGender("Andrei")).isEqualTo(Gender.MALE);
        assertThat(DataSeeder.guessGender("Luca")).isEqualTo(Gender.MALE);
        assertThat(DataSeeder.guessGender("Mircea")).isEqualTo(Gender.MALE);
        assertThat(DataSeeder.guessGender(null)).isEqualTo(Gender.MALE);
    }

    @Test
    void derivedBirthDatesAreStableAndInTheAgeRange() {
        LocalDate today = LocalDate.of(2026, 12, 9);
        for (long id = 1; id <= 200; id++) {
            int patientAge = Period.between(DataSeeder.derivedBirthDate(user(id, Role.PATIENT), today), today).getYears();
            int doctorAge = Period.between(DataSeeder.derivedBirthDate(user(id, Role.DOCTOR), today), today).getYears();
            assertThat(patientAge).isBetween(18, 85);
            assertThat(doctorAge).isBetween(30, 65);
        }
        assertThat(DataSeeder.derivedBirthDate(user(7, Role.PATIENT), today))
                .isEqualTo(DataSeeder.derivedBirthDate(user(7, Role.PATIENT), today));
    }

    private static User user(long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        return user;
    }
}
