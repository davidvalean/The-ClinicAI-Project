package com.clinic.backend.dto;

import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.DoctorSchedule;
import com.clinic.backend.entity.Gender;
import com.clinic.backend.service.AgePolicy;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

// averageRating is null while the doctor has fewer than ReviewService.MIN_REVIEWS_FOR_RATING reviews;
// reviewCount is always sent.
// gender and age are used to draw the avatar; the full birth date is not public.
public record DoctorProfileDto(
        Long id,
        String firstName,
        String lastName,
        String bio,
        Long specialtyId,
        String specialtyName,
        Gender gender,
        Integer age,
        List<DoctorScheduleDto> schedule,
        Double averageRating,
        long reviewCount
) {

    public static DoctorProfileDto from(Doctor doctor, DoctorRating rating, LocalDate today) {
        List<DoctorScheduleDto> schedule = doctor.getSchedules().stream()
                .sorted(Comparator.comparing(DoctorSchedule::getDayOfWeek))
                .map(DoctorScheduleDto::from)
                .toList();

        return new DoctorProfileDto(
                doctor.getId(),
                doctor.getUser().getFirstName(),
                doctor.getUser().getLastName(),
                doctor.getBio(),
                doctor.getSpecialty().getId(),
                doctor.getSpecialty().getName(),
                doctor.getGender(),
                AgePolicy.ageOn(doctor.getUser().getBirthDate(), today),
                schedule,
                rating.averageRating(),
                rating.reviewCount()
        );
    }
}
