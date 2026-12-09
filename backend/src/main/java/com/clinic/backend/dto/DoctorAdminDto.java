package com.clinic.backend.dto;

import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.DoctorSchedule;
import com.clinic.backend.entity.Gender;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

// The fields of the admin "Edit doctor" form. Only admins can read it, because it contains
// the full birth date; public endpoints only send the age.
public record DoctorAdminDto(
        Long id,
        String firstName,
        String lastName,
        Gender gender,
        LocalDate birthDate,
        Long specialtyId,
        String bio,
        List<DoctorScheduleDto> schedule
) {

    public static DoctorAdminDto from(Doctor doctor) {
        List<DoctorScheduleDto> schedule = doctor.getSchedules().stream()
                .sorted(Comparator.comparing(DoctorSchedule::getDayOfWeek))
                .map(DoctorScheduleDto::from)
                .toList();

        return new DoctorAdminDto(
                doctor.getId(),
                doctor.getUser().getFirstName(),
                doctor.getUser().getLastName(),
                doctor.getGender(),
                doctor.getUser().getBirthDate(),
                doctor.getSpecialty().getId(),
                doctor.getBio(),
                schedule
        );
    }
}
