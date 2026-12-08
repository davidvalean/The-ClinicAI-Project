package com.clinic.backend.service;

import com.clinic.backend.dto.AppointmentDto;
import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.ConflictException;
import com.clinic.backend.exception.ResourceNotFoundException;
import com.clinic.backend.repository.AppointmentRepository;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.ReviewRepository;
import com.clinic.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

// Unit tests for cancelling an appointment, by the patient and by the doctor.
// The repositories are mocks and "now" is fixed, so no database is needed.
@ExtendWith(MockitoExtension.class)
class AppointmentCancelTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 3, 10, 12, 0);

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private DoctorRepository doctorRepository;
    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private UserRepository userRepository;

    private AppointmentService service;

    private User patient;
    private User otherPatient;
    private User doctorUser;
    private User otherDoctorUser;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new AppointmentService(appointmentRepository, doctorRepository, userRepository, reviewRepository, fixedClock);

        patient = user(1L, Role.PATIENT);
        otherPatient = user(2L, Role.PATIENT);
        doctorUser = user(10L, Role.DOCTOR);
        otherDoctorUser = user(20L, Role.DOCTOR);

        Specialty specialty = new Specialty(1L, "Cardiology", null);
        doctor = new Doctor();
        doctor.setId(100L);
        doctor.setUser(doctorUser);
        doctor.setSpecialty(specialty);
    }

    // ---------- patient ----------

    @Test
    void patientCancelsOwnAppointmentMoreThan24hAhead() {
        Appointment appointment = appointmentStartingAt(NOW.plusDays(2));

        AppointmentDto result = service.cancel(appointment.getId(), patient);

        assertThat(result.status()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
    }

    @Test
    void patientCannotCancelLessThan24hAhead() {
        Appointment appointment = appointmentStartingAt(NOW.plusHours(23));

        assertThatThrownBy(() -> service.cancel(appointment.getId(), patient))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("24 hours");
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.SCHEDULED);
    }

    @Test
    void patientCannotCancelSomeoneElsesAppointment() {
        Appointment appointment = appointmentStartingAt(NOW.plusDays(2));

        assertThatThrownBy(() -> service.cancel(appointment.getId(), otherPatient))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ---------- doctor ----------

    @Test
    void doctorCancelsOwnAppointmentEvenLessThan24hAhead() {
        Appointment appointment = appointmentStartingAt(NOW.plusHours(2));

        AppointmentDto result = service.cancel(appointment.getId(), doctorUser);

        assertThat(result.status()).isEqualTo(AppointmentStatus.CANCELLED);
    }

    @Test
    void doctorCannotCancelAppointmentThatAlreadyStarted() {
        Appointment appointment = appointmentStartingAt(NOW.minusMinutes(10));

        assertThatThrownBy(() -> service.cancel(appointment.getId(), doctorUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already started");
    }

    @Test
    void doctorCannotCancelAnotherDoctorsAppointment() {
        Appointment appointment = appointmentStartingAt(NOW.plusDays(2));

        assertThatThrownBy(() -> service.cancel(appointment.getId(), otherDoctorUser))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ---------- both ----------

    @Test
    void alreadyCancelledAppointmentCannotBeCancelledAgain() {
        Appointment appointment = appointmentStartingAt(NOW.plusDays(2));
        appointment.setStatus(AppointmentStatus.CANCELLED);

        assertThatThrownBy(() -> service.cancel(appointment.getId(), patient))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.cancel(appointment.getId(), doctorUser))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void unknownAppointmentGives404() {
        when(appointmentRepository.findWithDetailsById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cancel(999L, patient))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private Appointment appointmentStartingAt(LocalDateTime start) {
        Appointment appointment = new Appointment();
        appointment.setId(50L);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setStartTime(start);
        appointment.setEndTime(start.plus(Appointment.DURATION));
        appointment.setStatus(AppointmentStatus.SCHEDULED);
        appointment.setCreatedAt(NOW.minusDays(5));
        when(appointmentRepository.findWithDetailsById(50L)).thenReturn(Optional.of(appointment));
        return appointment;
    }

    private static User user(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setFirstName("First" + id);
        user.setLastName("Last" + id);
        user.setEmail("user" + id + "@test.local");
        user.setRole(role);
        return user;
    }
}
