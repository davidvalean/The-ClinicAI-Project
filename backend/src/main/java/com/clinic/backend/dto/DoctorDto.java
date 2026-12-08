package com.clinic.backend.dto;

import com.clinic.backend.entity.Doctor;

// averageRating is null while the doctor has fewer than ReviewService.MIN_REVIEWS_FOR_RATING reviews;
// reviewCount is always sent.
public record DoctorDto(
        Long id,
        String firstName,
        String lastName,
        String bio,
        Long specialtyId,
        String specialtyName,
        Double averageRating,
        long reviewCount
) {

    public static DoctorDto from(Doctor doctor, DoctorRating rating) {
        return new DoctorDto(
                doctor.getId(),
                doctor.getUser().getFirstName(),
                doctor.getUser().getLastName(),
                doctor.getBio(),
                doctor.getSpecialty().getId(),
                doctor.getSpecialty().getName(),
                rating.averageRating(),
                rating.reviewCount()
        );
    }
}
