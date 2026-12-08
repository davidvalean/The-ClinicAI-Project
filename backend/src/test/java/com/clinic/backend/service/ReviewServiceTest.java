package com.clinic.backend.service;

import com.clinic.backend.dto.CreateReviewRequest;
import com.clinic.backend.dto.DoctorRating;
import com.clinic.backend.dto.DoctorRatingStats;
import com.clinic.backend.dto.ReviewDto;
import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Review;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.ConflictException;
import com.clinic.backend.exception.ForbiddenOperationException;
import com.clinic.backend.exception.InvalidRequestException;
import com.clinic.backend.exception.ResourceNotFoundException;
import com.clinic.backend.repository.AppointmentRepository;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.ReviewRepository;
import com.clinic.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReviewServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 3, 10, 12, 0);
    private static final Long APPOINTMENT_ID = 7L;

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private DoctorRepository doctorRepository;
    @Mock
    private UserRepository userRepository;

    private ReviewService service;
    private User patient;
    private User otherPatient;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new ReviewService(reviewRepository, appointmentRepository, doctorRepository, userRepository, fixedClock);

        patient = user(1L, "Ana", "Pavel");
        otherPatient = user(2L, "Mihai", "Radu");
        doctor = new Doctor();
        doctor.setId(10L);

        when(userRepository.getReferenceById(1L)).thenReturn(patient);
        when(reviewRepository.saveAndFlush(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // ---------- creating a review ----------

    @Test
    void completedOwnAppointmentCanBeReviewed() {
        givenAppointment(patient, AppointmentStatus.COMPLETED);

        ReviewDto result = service.create(new CreateReviewRequest(APPOINTMENT_ID, 5, "  Very kind.  "), patient);

        ArgumentCaptor<Review> saved = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getDoctor()).isSameAs(doctor);
        assertThat(saved.getValue().getPatient()).isSameAs(patient);
        assertThat(saved.getValue().getRating()).isEqualTo(5);
        assertThat(saved.getValue().getComment()).isEqualTo("Very kind.");
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(result.patientName()).isEqualTo("Ana P.");
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"SCHEDULED", "CANCELLED"})
    void appointmentThatIsNotCompletedCannotBeReviewed(AppointmentStatus status) {
        givenAppointment(patient, status);

        assertThatThrownBy(() -> service.create(new CreateReviewRequest(APPOINTMENT_ID, 5, null), patient))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Only completed appointments can be reviewed");
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    void appointmentOfAnotherPatientCannotBeReviewed() {
        givenAppointment(otherPatient, AppointmentStatus.COMPLETED);

        assertThatThrownBy(() -> service.create(new CreateReviewRequest(APPOINTMENT_ID, 5, null), patient))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessage("You can only review your own appointments");
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    void appointmentCannotBeReviewedTwice() {
        givenAppointment(patient, AppointmentStatus.COMPLETED);
        when(reviewRepository.existsByAppointmentId(APPOINTMENT_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateReviewRequest(APPOINTMENT_ID, 4, null), patient))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This appointment has already been reviewed");
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    void secondReviewSentAtTheSameTimeIsStoppedByTheUniqueConstraint() {
        givenAppointment(patient, AppointmentStatus.COMPLETED);
        when(reviewRepository.saveAndFlush(any(Review.class))).thenThrow(new DataIntegrityViolationException("uk"));

        assertThatThrownBy(() -> service.create(new CreateReviewRequest(APPOINTMENT_ID, 4, null), patient))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void missingAppointmentGives404() {
        when(appointmentRepository.findWithPatientById(APPOINTMENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateReviewRequest(APPOINTMENT_ID, 4, null), patient))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------- the doctor's rating ----------

    @Test
    void averageIsHiddenBelowThreeReviews() {
        assertThat(ReviewService.MIN_REVIEWS_FOR_RATING).isEqualTo(3);
        assertThat(ReviewService.toRating(5.0, 1)).isEqualTo(new DoctorRating(null, 1));
        assertThat(ReviewService.toRating(4.5, 2)).isEqualTo(new DoctorRating(null, 2));
    }

    @Test
    void averageIsShownFromThreeReviewsRoundedToOneDecimal() {
        assertThat(ReviewService.toRating(13 / 3.0, 3)).isEqualTo(new DoctorRating(4.3, 3));
        assertThat(ReviewService.toRating(19 / 4.0, 4)).isEqualTo(new DoctorRating(4.8, 4));
        assertThat(ReviewService.toRating(14 / 3.0, 3)).isEqualTo(new DoctorRating(4.7, 3));
        assertThat(ReviewService.toRating(5.0, 10)).isEqualTo(new DoctorRating(5.0, 10));
    }

    @Test
    void ratingsForUsesTheStatsFromTheDatabase() {
        when(reviewRepository.findRatingStats(List.of(1L, 2L, 3L))).thenReturn(List.of(
                new DoctorRatingStats(1L, 4.5, 2L),
                new DoctorRatingStats(2L, 11 / 3.0, 3L)));

        Map<Long, DoctorRating> ratings = service.ratingsFor(List.of(1L, 2L, 3L));

        assertThat(ratings.get(1L)).isEqualTo(new DoctorRating(null, 2));
        assertThat(ratings.get(2L)).isEqualTo(new DoctorRating(3.7, 3));
        assertThat(ratings).doesNotContainKey(3L);
        assertThat(service.ratingsFor(List.of())).isEmpty();
    }

    private void givenAppointment(User owner, AppointmentStatus status) {
        Appointment appointment = new Appointment();
        appointment.setId(APPOINTMENT_ID);
        appointment.setPatient(owner);
        appointment.setDoctor(doctor);
        appointment.setStatus(status);
        when(appointmentRepository.findWithPatientById(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
    }

    private static User user(Long id, String firstName, String lastName) {
        User user = new User();
        user.setId(id);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(firstName.toLowerCase() + "@example.com");
        return user;
    }
}
