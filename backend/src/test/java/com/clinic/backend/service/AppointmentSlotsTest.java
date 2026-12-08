package com.clinic.backend.service;

import com.clinic.backend.dto.TimeSlotDto;
import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.DoctorSchedule;
import com.clinic.backend.exception.InvalidRequestException;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests for GET /api/doctors/{id}/slots: 30-minute slots from the doctor's schedule
// minus the booked appointments. The repositories are mocks and "now" is fixed.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppointmentSlotsTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    // Tuesday, 10 March 2026, at noon.
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 3, 10, 12, 0);
    private static final LocalDate TODAY = NOW.toLocalDate();
    private static final LocalDate NEXT_MONDAY = LocalDate.of(2026, 3, 16);
    private static final LocalDate NEXT_SATURDAY = LocalDate.of(2026, 3, 14);
    private static final long DOCTOR_ID = 100L;

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private DoctorRepository doctorRepository;
    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private UserRepository userRepository;

    private AppointmentService service;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new AppointmentService(appointmentRepository, doctorRepository, userRepository, reviewRepository, fixedClock);

        doctor = new Doctor();
        doctor.setId(DOCTOR_ID);
        when(doctorRepository.findWithDetailsById(DOCTOR_ID)).thenReturn(Optional.of(doctor));
        when(appointmentRepository.findOverlapping(eq(DOCTOR_ID), eq(AppointmentStatus.SCHEDULED), any(), any()))
                .thenReturn(List.of());
    }

    private void works(DayOfWeek day, String from, String to) {
        doctor.getSchedules().add(new DoctorSchedule(null, doctor, day, LocalTime.parse(from), LocalTime.parse(to)));
    }

    private void booked(LocalDateTime start, LocalDateTime end) {
        Appointment appointment = new Appointment();
        appointment.setStartTime(start);
        appointment.setEndTime(end);
        appointment.setStatus(AppointmentStatus.SCHEDULED);
        when(appointmentRepository.findOverlapping(eq(DOCTOR_ID), eq(AppointmentStatus.SCHEDULED), any(), any()))
                .thenReturn(List.of(appointment));
    }

    private static List<String> startTimes(List<TimeSlotDto> slots) {
        return slots.stream().map(slot -> slot.startTime().toLocalTime().toString()).toList();
    }

    @Test
    void scheduleIsSplitIntoThirtyMinuteSlots() {
        works(DayOfWeek.MONDAY, "09:00", "11:00");

        List<TimeSlotDto> slots = service.findFreeSlots(DOCTOR_ID, NEXT_MONDAY);

        assertThat(startTimes(slots)).containsExactly("09:00", "09:30", "10:00", "10:30");
        assertThat(slots).allSatisfy(slot ->
                assertThat(slot.endTime()).isEqualTo(slot.startTime().plus(Appointment.DURATION)));
        assertThat(slots.get(0).startTime().toLocalDate()).isEqualTo(NEXT_MONDAY);
    }

    @Test
    void slotThatWouldEndAfterTheScheduleIsLeftOut() {
        works(DayOfWeek.MONDAY, "09:00", "10:45");

        assertThat(startTimes(service.findFreeSlots(DOCTOR_ID, NEXT_MONDAY)))
                .containsExactly("09:00", "09:30", "10:00");
    }

    @Test
    void onlyTheScheduleOfThatWeekdayIsUsed() {
        works(DayOfWeek.MONDAY, "09:00", "10:00");
        works(DayOfWeek.WEDNESDAY, "14:00", "15:00");

        assertThat(startTimes(service.findFreeSlots(DOCTOR_ID, NEXT_MONDAY))).containsExactly("09:00", "09:30");
    }

    @Test
    void dayWithoutScheduleHasNoSlots() {
        works(DayOfWeek.MONDAY, "09:00", "17:00");

        assertThat(service.findFreeSlots(DOCTOR_ID, NEXT_SATURDAY)).isEmpty();
        verify(appointmentRepository, never()).findOverlapping(anyLong(), any(), any(), any());
    }

    @Test
    void bookedSlotIsRemoved() {
        works(DayOfWeek.MONDAY, "09:00", "11:00");
        booked(NEXT_MONDAY.atTime(9, 30), NEXT_MONDAY.atTime(10, 0));

        assertThat(startTimes(service.findFreeSlots(DOCTOR_ID, NEXT_MONDAY)))
                .containsExactly("09:00", "10:00", "10:30");
    }

    @Test
    void appointmentOffTheGridBlocksEverySlotItOverlaps() {
        works(DayOfWeek.MONDAY, "09:00", "11:00");
        // 09:15-09:45 overlaps both 09:00-09:30 and 09:30-10:00.
        booked(NEXT_MONDAY.atTime(9, 15), NEXT_MONDAY.atTime(9, 45));

        assertThat(startTimes(service.findFreeSlots(DOCTOR_ID, NEXT_MONDAY))).containsExactly("10:00", "10:30");
    }

    @Test
    void bookedSlotsAreLookedUpForTheWholeDay() {
        works(DayOfWeek.MONDAY, "09:00", "10:00");

        service.findFreeSlots(DOCTOR_ID, NEXT_MONDAY);

        verify(appointmentRepository).findOverlapping(DOCTOR_ID, AppointmentStatus.SCHEDULED,
                NEXT_MONDAY.atStartOfDay(), NEXT_MONDAY.plusDays(1).atStartOfDay());
    }

    @Test
    void todayOnlyShowsSlotsThatHaveNotStartedYet() {
        works(DayOfWeek.TUESDAY, "10:00", "14:00");

        // It is 12:00, so the 12:00 slot has already started.
        assertThat(startTimes(service.findFreeSlots(DOCTOR_ID, TODAY)))
                .containsExactly("12:30", "13:00", "13:30");
    }

    @Test
    void pastDateIsRejected() {
        works(DayOfWeek.MONDAY, "09:00", "17:00");

        assertThatThrownBy(() -> service.findFreeSlots(DOCTOR_ID, TODAY.minusDays(1)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("in the past");
    }

    @Test
    void unknownDoctorGives404() {
        when(doctorRepository.findWithDetailsById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findFreeSlots(999L, NEXT_MONDAY))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
