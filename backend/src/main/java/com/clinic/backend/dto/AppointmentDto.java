package com.clinic.backend.dto;

import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.Doctor;

import java.time.LocalDateTime;

public record AppointmentDto(
        Long id,
        Long doctorId,
        String doctorFirstName,
        String doctorLastName,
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
    public static AppointmentDto from(Appointment appointment) {
        return from(appointment, false);
    }

    public static AppointmentDto from(Appointment appointment, boolean reviewed) {
        Doctor doctor = appointment.getDoctor();
        return new AppointmentDto(
                appointment.getId(),
                doctor.getId(),
                doctor.getUser().getFirstName(),
                doctor.getUser().getLastName(),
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
