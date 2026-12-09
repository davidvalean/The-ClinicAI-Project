package com.clinic.backend.service;

import com.clinic.backend.dto.AppointmentDto;
import com.clinic.backend.dto.CreateAppointmentRequest;
import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.DoctorSchedule;
import com.clinic.backend.entity.Gender;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.ConflictException;
import com.clinic.backend.exception.InvalidRequestException;
import com.clinic.backend.exception.ResourceNotFoundException;
import com.clinic.backend.repository.AppointmentRepository;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.ReviewRepository;
import com.clinic.backend.repository.UserRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests for POST /api/appointments: the booking rules (not in the past, only on a slot of the
// doctor's schedule, no overlap, at most one appointment per day with the same doctor) and the
// validation annotations of CreateAppointmentRequest.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppointmentBookingTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    // Tuesday, 10 March 2026, at noon. The doctor works on Mondays and Tuesdays, 09:00-13:00.
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 3, 10, 12, 0);
    private static final LocalDate NEXT_MONDAY = LocalDate.of(2026, 3, 16);
    private static final LocalDateTime FREE_SLOT = NEXT_MONDAY.atTime(10, 0);
    private static final long DOCTOR_ID = 100L;

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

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

    @BeforeAll
    static void createValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new AppointmentService(appointmentRepository, doctorRepository, userRepository, reviewRepository, fixedClock);

        patient = new User();
        patient.setId(1L);
        patient.setRole(Role.PATIENT);

        User doctorUser = new User();
        doctorUser.setId(10L);
        doctorUser.setFirstName("Andrei");
        doctorUser.setLastName("Popescu");
        doctorUser.setBirthDate(LocalDate.of(1971, 5, 14));
        doctorUser.setRole(Role.DOCTOR);

        Doctor doctor = new Doctor();
        doctor.setId(DOCTOR_ID);
        doctor.setUser(doctorUser);
        doctor.setSpecialty(new Specialty(1L, "Cardiology", null));
        doctor.setGender(Gender.MALE);
        for (DayOfWeek day : new DayOfWeek[]{DayOfWeek.MONDAY, DayOfWeek.TUESDAY}) {
            doctor.getSchedules().add(new DoctorSchedule(null, doctor, day, LocalTime.of(9, 0), LocalTime.of(13, 0)));
        }

        when(doctorRepository.findByIdForUpdate(DOCTOR_ID)).thenReturn(Optional.of(doctor));
        when(userRepository.getReferenceById(1L)).thenReturn(patient);
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(invocation -> {
            Appointment saved = invocation.getArgument(0);
            saved.setId(500L);
            return saved;
        });
    }

    private static CreateAppointmentRequest request(LocalDateTime start) {
        return new CreateAppointmentRequest(DOCTOR_ID, start, "Control anual");
    }

    // ---------- booking rules ----------

    @Test
    void freeSlotIsBooked() {
        AppointmentDto result = service.create(request(FREE_SLOT), patient);

        assertThat(result.id()).isEqualTo(500L);
        assertThat(result.doctorId()).isEqualTo(DOCTOR_ID);
        assertThat(result.doctorFirstName()).isEqualTo("Andrei");
        assertThat(result.specialtyName()).isEqualTo("Cardiology");
        assertThat(result.startTime()).isEqualTo(FREE_SLOT);
        assertThat(result.endTime()).isEqualTo(FREE_SLOT.plusMinutes(30));
        assertThat(result.status()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(result.reason()).isEqualTo("Control anual");
        assertThat(result.createdAt()).isEqualTo(NOW);
        assertThat(result.doctorGender()).isEqualTo(Gender.MALE);
        assertThat(result.doctorAge()).isEqualTo(54);

        ArgumentCaptor<Appointment> saved = ArgumentCaptor.forClass(Appointment.class);
        verify(appointmentRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getPatient()).isSameAs(patient);
    }

    @Test
    void laterTodayIsAllowed() {
        AppointmentDto result = service.create(request(NOW.plusMinutes(30)), patient);

        assertThat(result.startTime()).isEqualTo(NOW.plusMinutes(30));
    }

    @Test
    void startInThePastIsRejected() {
        assertThatThrownBy(() -> service.create(request(NOW.minusDays(1).withHour(10).withMinute(0)), patient))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("past");
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void slotThatStartsRightNowIsRejected() {
        assertThatThrownBy(() -> service.create(request(NOW), patient))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("past");
    }

    @Test
    void startBetweenTwoSlotsIsRejected() {
        assertThatThrownBy(() -> service.create(request(NEXT_MONDAY.atTime(10, 15)), patient))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("not a slot");
    }

    @Test
    void startOutsideWorkingHoursIsRejected() {
        // The last slot is 12:30-13:00; 13:00 would end after the schedule.
        assertThatThrownBy(() -> service.create(request(NEXT_MONDAY.atTime(13, 0)), patient))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("not a slot");
    }

    @Test
    void dayWithoutScheduleIsRejected() {
        LocalDateTime saturday = LocalDate.of(2026, 3, 14).atTime(10, 0);

        assertThatThrownBy(() -> service.create(request(saturday), patient))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("not a slot");
    }

    @Test
    void slotAlreadyBookedIsRejected() {
        when(appointmentRepository.existsOverlapping(DOCTOR_ID, AppointmentStatus.SCHEDULED,
                FREE_SLOT, FREE_SLOT.plusMinutes(30))).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(FREE_SLOT), patient))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already booked");
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void secondAppointmentWithTheSameDoctorOnTheSameDayIsRejected() {
        when(appointmentRepository.existsForPatientOnDay(1L, DOCTOR_ID, AppointmentStatus.SCHEDULED,
                NEXT_MONDAY.atStartOfDay(), NEXT_MONDAY.plusDays(1).atStartOfDay())).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(FREE_SLOT), patient))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already have an appointment");
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void sameSlotBookedAtTheSameMomentByAnotherPatientGives409() {
        // The database unique constraint catches the race that the checks above cannot see.
        when(appointmentRepository.saveAndFlush(any(Appointment.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> service.create(request(FREE_SLOT), patient))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already booked");
    }

    @Test
    void unknownDoctorGives404() {
        when(doctorRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateAppointmentRequest(999L, FREE_SLOT, null), patient))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(appointmentRepository, never()).existsOverlapping(anyLong(), any(), any(), any());
    }

    @Test
    void onlyScheduledAppointmentsAreCheckedForOverlap() {
        // Only SCHEDULED appointments are checked, so a cancelled one leaves the slot free.
        service.create(request(FREE_SLOT), patient);

        verify(appointmentRepository).existsOverlapping(eq(DOCTOR_ID), eq(AppointmentStatus.SCHEDULED), any(), any());
    }

    // ---------- at most 3 scheduled appointments with the same doctor in any 7 consecutive days ----------

    private void givenScheduledWithDoctorOn(LocalDate... days) {
        when(appointmentRepository.findStartTimesForPatientAndDoctor(eq(1L), eq(DOCTOR_ID),
                eq(AppointmentStatus.SCHEDULED), any(), any()))
                .thenReturn(java.util.Arrays.stream(days).map(day -> day.atTime(9, 0)).toList());
    }

    @Test
    void weeklyLimitLooksAtSixDaysBeforeAndAfterTheNewDay() {
        service.create(request(FREE_SLOT), patient);

        // Windows that contain Monday 16 March start between 10 and 16 March and end by 22 March.
        verify(appointmentRepository).findStartTimesForPatientAndDoctor(1L, DOCTOR_ID, AppointmentStatus.SCHEDULED,
                LocalDate.of(2026, 3, 10).atStartOfDay(), LocalDate.of(2026, 3, 23).atStartOfDay());
    }

    @Test
    void thirdAppointmentInSevenDaysIsAllowed() {
        givenScheduledWithDoctorOn(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 13));

        assertThat(service.create(request(FREE_SLOT), patient).id()).isEqualTo(500L);
    }

    @Test
    void fourthAppointmentInSevenDaysIsRejected() {
        givenScheduledWithDoctorOn(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 12), LocalDate.of(2026, 3, 13));

        assertThatThrownBy(() -> service.create(request(FREE_SLOT), patient))
                .isInstanceOf(ConflictException.class)
                .hasMessage("You can have at most 3 scheduled appointments with the same doctor in any 7 consecutive days");
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void laterAppointmentsAlsoCountTowardsTheLimit() {
        // 16 (new), 20, 21 and 22 March all fall in the window 16-22 March.
        givenScheduledWithDoctorOn(LocalDate.of(2026, 3, 20), LocalDate.of(2026, 3, 21), LocalDate.of(2026, 3, 22));

        assertThatThrownBy(() -> service.create(request(FREE_SLOT), patient))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void appointmentsSpreadOverMoreThanSevenDaysAreAllowed() {
        // Every 7-day window that contains 16 March has at most 2 of them, so 3 with the new one.
        givenScheduledWithDoctorOn(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 11), LocalDate.of(2026, 3, 22));

        assertThat(service.create(request(FREE_SLOT), patient).id()).isEqualTo(500L);
    }

    // ---------- request validation (@Valid in the controller) ----------

    @Test
    void validRequestHasNoViolations() {
        assertThat(validator.validate(request(FREE_SLOT))).isEmpty();
        assertThat(validator.validate(new CreateAppointmentRequest(DOCTOR_ID, FREE_SLOT, null))).isEmpty();
    }

    @Test
    void doctorAndStartTimeAreRequired() {
        Set<ConstraintViolation<CreateAppointmentRequest>> violations =
                validator.validate(new CreateAppointmentRequest(null, null, null));

        assertThat(violations).extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("doctorId", "startTime");
    }

    @Test
    void reasonLongerThan500CharactersIsRejected() {
        assertThat(validator.validate(new CreateAppointmentRequest(DOCTOR_ID, FREE_SLOT, "a".repeat(500)))).isEmpty();

        Set<ConstraintViolation<CreateAppointmentRequest>> violations =
                validator.validate(new CreateAppointmentRequest(DOCTOR_ID, FREE_SLOT, "a".repeat(501)));
        assertThat(violations).extracting(v -> v.getPropertyPath().toString()).containsExactly("reason");
    }
}
