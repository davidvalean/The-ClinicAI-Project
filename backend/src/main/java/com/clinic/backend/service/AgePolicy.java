package com.clinic.backend.service;

import com.clinic.backend.exception.InvalidRequestException;

import java.time.LocalDate;
import java.time.Period;

// Age rules shared by patient registration and doctor accounts.
public final class AgePolicy {

    public static final int MIN_AGE = 18;
    // Anything older is treated as a typo (e.g. 1092 instead of 1992).
    public static final int MAX_AGE = 120;

    private AgePolicy() {
    }

    // Whole years between birthDate and today; null when the birth date is unknown.
    public static Integer ageOn(LocalDate birthDate, LocalDate today) {
        return birthDate == null ? null : Period.between(birthDate, today).getYears();
    }

    // Someone born on 2008-12-09 turns 18 on 2026-12-09 and may register from that day.
    public static void requireAdult(LocalDate birthDate, LocalDate today) {
        if (birthDate == null) {
            throw new InvalidRequestException("Birth date is required");
        }
        if (birthDate.isAfter(today)) {
            throw new InvalidRequestException("Birth date cannot be in the future");
        }
        int age = ageOn(birthDate, today);
        if (age < MIN_AGE) {
            throw new InvalidRequestException("You must be at least " + MIN_AGE + " years old");
        }
        if (age > MAX_AGE) {
            throw new InvalidRequestException("Birth date is not valid");
        }
    }
}
