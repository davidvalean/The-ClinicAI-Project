package com.clinic.backend.service;

import com.clinic.backend.dto.DoctorDto;
import com.clinic.backend.dto.DoctorRating;
import com.clinic.backend.dto.RecommendedDoctorDto;
import com.clinic.backend.dto.TimeSlotDto;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.ResourceNotFoundException;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.SpecialtyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit test: the free slots come from a mocked AppointmentService, so we control exactly
// which doctor is free on which day.
@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDate TODAY = LocalDate.of(2026, 3, 10);
    private static final Long SPECIALTY_ID = 5L;

    @Mock
    private DoctorRepository doctorRepository;
    @Mock
    private SpecialtyRepository specialtyRepository;
    @Mock
    private AppointmentService appointmentService;
    @Mock
    private ReviewService reviewService;

    private RecommendationService service;

    private Doctor freeInThreeDays;
    private Doctor freeToday;
    private Doctor neverFree;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TODAY.atTime(8, 0).atZone(ZONE).toInstant(), ZONE);
        service = new RecommendationService(doctorRepository, specialtyRepository, appointmentService, reviewService, fixedClock);

        Specialty specialty = new Specialty(SPECIALTY_ID, "Cardiology", null);
        freeInThreeDays = doctor(1L, specialty);
        freeToday = doctor(2L, specialty);
        neverFree = doctor(3L, specialty);

        lenient().when(specialtyRepository.existsById(SPECIALTY_ID)).thenReturn(true);
        lenient().when(doctorRepository.findBySpecialtyId(eq(SPECIALTY_ID), any(Sort.class)))
                .thenReturn(List.of(freeInThreeDays, freeToday, neverFree));

        // By default nobody has reviews (the order then depends only on the first free slot).
        lenient().when(reviewService.ratingsFor(any())).thenReturn(Map.of());

        // By default nobody has free slots; each test below opens some.
        lenient().when(appointmentService.findFreeSlots(anyLong(), any(LocalDate.class))).thenReturn(List.of());
        lenient().when(appointmentService.findFreeSlots(1L, TODAY.plusDays(3)))
                .thenReturn(slots(TODAY.plusDays(3), 9, 4));
        lenient().when(appointmentService.findFreeSlots(2L, TODAY))
                .thenReturn(slots(TODAY, 14, 1));
        lenient().when(appointmentService.findFreeSlots(2L, TODAY.plusDays(1)))
                .thenReturn(slots(TODAY.plusDays(1), 9, 2));
    }

    @Test
    void earliestAvailableDoctorComesFirstAndBusyDoctorsAreLeftOut() {
        List<RecommendedDoctorDto> result = service.findAvailableDoctors(SPECIALTY_ID, null);

        assertThat(result).extracting(d -> d.doctor().id()).containsExactly(2L, 1L);
    }

    @Test
    void eachDoctorGetsAtMostThreeSlotsCollectedAcrossDays() {
        List<RecommendedDoctorDto> result = service.findAvailableDoctors(SPECIALTY_ID, null);

        // Doctor 2: 1 slot today + 2 tomorrow. Doctor 1: 4 slots on one day, cut to 3.
        assertThat(result.get(0).freeSlots()).hasSize(3);
        assertThat(result.get(0).freeSlots().get(0).startTime()).isEqualTo(TODAY.atTime(14, 0));
        assertThat(result.get(0).freeSlots().get(2).startTime()).isEqualTo(TODAY.plusDays(1).atTime(9, 30));
        assertThat(result.get(1).freeSlots()).hasSize(3);
    }

    @Test
    void stopsLookingOnceADoctorHasEnoughSlots() {
        service.findAvailableDoctors(SPECIALTY_ID, null);

        // Doctor 1 has 4 slots on day 3, so days 4-6 are never asked for.
        verify(appointmentService, never()).findFreeSlots(1L, TODAY.plusDays(4));
    }

    @Test
    void onlyLooksSevenDaysAhead() {
        service.findAvailableDoctors(SPECIALTY_ID, null);

        verify(appointmentService).findFreeSlots(3L, TODAY.plusDays(6));
        verify(appointmentService, never()).findFreeSlots(3L, TODAY.plusDays(7));
    }

    @Test
    void limitIsRespectedAndKeptInBounds() {
        assertThat(service.findAvailableDoctors(SPECIALTY_ID, 1)).hasSize(1);
        assertThat(service.findAvailableDoctors(SPECIALTY_ID, 0)).hasSize(1);
        assertThat(service.findAvailableDoctors(SPECIALTY_ID, 500)).hasSize(2);
    }

    // ---------- order by rating ----------
    // Doctor 2 is free today, doctor 1 only in three days.

    @Test
    void doctorWithAShownRatingComesBeforeUnratedDoctorsEvenWithALaterSlot() {
        when(reviewService.ratingsFor(any())).thenReturn(Map.of(1L, new DoctorRating(3.1, 3)));

        List<RecommendedDoctorDto> result = service.findAvailableDoctors(SPECIALTY_ID, null);

        assertThat(result).extracting(d -> d.doctor().id()).containsExactly(1L, 2L);
        assertThat(result.get(0).doctor().averageRating()).isEqualTo(3.1);
        assertThat(result.get(1).doctor().averageRating()).isNull();
        assertThat(result.get(1).doctor().reviewCount()).isZero();
    }

    @Test
    void ratedDoctorsAreOrderedByAverageDescending() {
        when(reviewService.ratingsFor(any())).thenReturn(Map.of(
                1L, new DoctorRating(4.8, 3),
                2L, new DoctorRating(4.2, 10)));

        assertThat(service.findAvailableDoctors(SPECIALTY_ID, null))
                .extracting(d -> d.doctor().id()).containsExactly(1L, 2L);
    }

    @Test
    void sameAverageIsBrokenByTheEarliestFreeSlot() {
        when(reviewService.ratingsFor(any())).thenReturn(Map.of(
                1L, new DoctorRating(4.5, 8),
                2L, new DoctorRating(4.5, 3)));

        assertThat(service.findAvailableDoctors(SPECIALTY_ID, null))
                .extracting(d -> d.doctor().id()).containsExactly(2L, 1L);
    }

    @Test
    void doctorWithTooFewReviewsCountsAsUnrated() {
        // Two reviews of 5 stars do not show an average, so they do not move the doctor up.
        when(reviewService.ratingsFor(any())).thenReturn(Map.of(1L, new DoctorRating(null, 2)));

        List<RecommendedDoctorDto> result = service.findAvailableDoctors(SPECIALTY_ID, null);

        assertThat(result).extracting(d -> d.doctor().id()).containsExactly(2L, 1L);
        assertThat(result.get(1).doctor().reviewCount()).isEqualTo(2);
    }

    @Test
    void ratingIsAppliedBeforeTheLimit() {
        when(reviewService.ratingsFor(any())).thenReturn(Map.of(1L, new DoctorRating(4.0, 3)));

        assertThat(service.findAvailableDoctors(SPECIALTY_ID, 1))
                .extracting(d -> d.doctor().id()).containsExactly(1L);
    }

    @Test
    void orderIsDeterministicWhenRatingAndFirstSlotAreEqual() {
        TimeSlotDto slot = new TimeSlotDto(TODAY.atTime(9, 0), TODAY.atTime(9, 30));
        RecommendedDoctorDto a = recommended(4L, new DoctorRating(4.5, 3), slot);
        RecommendedDoctorDto b = recommended(9L, new DoctorRating(4.5, 6), slot);
        RecommendedDoctorDto c = recommended(6L, DoctorRating.NONE, slot);
        RecommendedDoctorDto d = recommended(5L, DoctorRating.NONE, slot);

        List<RecommendedDoctorDto> sorted = java.util.stream.Stream.of(b, d, a, c)
                .sorted(RecommendationService.RECOMMENDATION_ORDER).toList();

        assertThat(sorted).extracting(r -> r.doctor().id()).containsExactly(4L, 9L, 5L, 6L);
    }

    @Test
    void unknownSpecialtyGives404() {
        when(specialtyRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.findAvailableDoctors(99L, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // "count" consecutive 30-minute slots starting at the given hour.
    private static List<TimeSlotDto> slots(LocalDate day, int hour, int count) {
        LocalDateTime start = day.atTime(hour, 0);
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new TimeSlotDto(start.plusMinutes(30L * i), start.plusMinutes(30L * (i + 1))))
                .toList();
    }

    private static RecommendedDoctorDto recommended(Long id, DoctorRating rating, TimeSlotDto firstSlot) {
        Doctor doctor = doctor(id, new Specialty(SPECIALTY_ID, "Cardiology", null));
        return new RecommendedDoctorDto(DoctorDto.from(doctor, rating, TODAY), List.of(firstSlot));
    }

    private static Doctor doctor(Long id, Specialty specialty) {
        User user = new User();
        user.setId(100 + id);
        user.setFirstName("Doctor");
        user.setLastName("No" + id);
        Doctor doctor = new Doctor();
        doctor.setId(id);
        doctor.setUser(user);
        doctor.setSpecialty(specialty);
        return doctor;
    }
}
