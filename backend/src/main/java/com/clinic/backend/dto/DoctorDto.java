package com.clinic.backend.dto;

import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Gender;
import com.clinic.backend.service.AgePolicy;

import java.time.LocalDate;

// averageRating is null while the doctor has fewer than ReviewService.MIN_REVIEWS_FOR_RATING reviews;
// reviewCount is always sent.
// gender and age are used to draw the avatar; the full birth date is not public.
public record DoctorDto(
        Long id,
        String firstName,
        String lastName,
        String bio,
        Long specialtyId,
        String specialtyName,
        Gender gender,
        Integer age,
        Double averageRating,
        long reviewCount
) {

    public static DoctorDto from(Doctor doctor, DoctorRating rating, LocalDate today) {
        return new DoctorDto(
                doctor.getId(),
                doctor.getUser().getFirstName(),
                doctor.getUser().getLastName(),
                doctor.getBio(),
                doctor.getSpecialty().getId(),
                doctor.getSpecialty().getName(),
                doctor.getGender(),
                AgePolicy.ageOn(doctor.getUser().getBirthDate(), today),
                rating.averageRating(),
                rating.reviewCount()
        );
    }
}
