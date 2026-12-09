package com.clinic.backend.dto;

import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Gender;
import com.clinic.backend.service.AgePolicy;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record AppointmentDto(
        Long id,
        Long doctorId,
        String doctorFirstName,
        String doctorLastName,
        // For the doctor's avatar.
        Gender doctorGender,
        Integer doctorAge,
        String specialtyName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        AppointmentStatus status,
        String reason,
        LocalDateTime createdAt,
        // True when the patient has already left a review for this appointment,
        // so the frontend knows where to show the "Leave a review" button.
        boolean reviewed
) {

    // For appointments that cannot have a review yet (just booked or just cancelled).
    public static AppointmentDto from(Appointment appointment, LocalDate today) {
        return from(appointment, false, today);
    }

    public static AppointmentDto from(Appointment appointment, boolean reviewed, LocalDate today) {
        Doctor doctor = appointment.getDoctor();
        return new AppointmentDto(
                appointment.getId(),
                doctor.getId(),
                doctor.getUser().getFirstName(),
                doctor.getUser().getLastName(),
                doctor.getGender(),
                AgePolicy.ageOn(doctor.getUser().getBirthDate(), today),
                doctor.getSpecialty().getName(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                appointment.getStatus(),
                appointment.getReason(),
                appointment.getCreatedAt(),
                reviewed
        );
    }
}
