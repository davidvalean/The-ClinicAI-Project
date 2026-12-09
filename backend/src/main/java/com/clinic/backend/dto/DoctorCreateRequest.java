package com.clinic.backend.dto;

import com.clinic.backend.entity.Gender;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record DoctorCreateRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must be at most 100 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must be at most 100 characters")
        String lastName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email is not valid")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must have between 8 and 72 characters")
        String password,

        String phone,

        @NotNull(message = "Specialty is required")
        Long specialtyId,

        @Size(max = 1000, message = "Bio must be at most 1000 characters")
        String bio,

        // Used for the avatar; MALE or FEMALE.
        @NotNull(message = "Gender is required")
        Gender gender,

        // The doctor must be at least 18 years old (checked in DoctorService).
        @NotNull(message = "Birth date is required")
        LocalDate birthDate,

        List<@Valid DoctorScheduleRequest> schedule
) {}
