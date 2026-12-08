package com.clinic.backend.service;

import com.clinic.backend.dto.CreateReviewRequest;
import com.clinic.backend.dto.DoctorRating;
import com.clinic.backend.dto.DoctorRatingStats;
import com.clinic.backend.dto.PageResponse;
import com.clinic.backend.dto.ReviewDto;
import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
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
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReviewService {

    // Below this number of reviews the average is not shown (it would say little about the doctor).
    public static final int MIN_REVIEWS_FOR_RATING = 3;

    static final int DEFAULT_PAGE_SIZE = 10;
    static final int MAX_PAGE_SIZE = 50;

    // Newest first; the id breaks ties so the order is always the same.
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final ReviewRepository reviewRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    // A patient reviews one of their own completed appointments, at most once.
    @Transactional
    public ReviewDto create(CreateReviewRequest request, User currentUser) {
        Long appointmentId = request.appointmentId();
        Appointment appointment = appointmentRepository.findWithPatientById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment with id " + appointmentId + " not found"));

        if (!appointment.getPatient().getId().equals(currentUser.getId())) {
            throw new ForbiddenOperationException("You can only review your own appointments");
        }
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new InvalidRequestException("Only completed appointments can be reviewed (this one is "
                    + appointment.getStatus() + ")");
        }
        if (reviewRepository.existsByAppointmentId(appointmentId)) {
            throw new ConflictException("This appointment has already been reviewed");
        }

        Review review = new Review();
        review.setAppointment(appointment);
        review.setPatient(userRepository.getReferenceById(currentUser.getId()));
        review.setDoctor(appointment.getDoctor());
        review.setRating(request.rating());
        review.setComment(request.comment());
        review.setCreatedAt(LocalDateTime.now(clock));

        try {
            // saveAndFlush sends the INSERT now, so the unique constraint on appointment_id
            // (two requests at the same time) is caught here.
            Review saved = reviewRepository.saveAndFlush(review);
            return ReviewDto.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("This appointment has already been reviewed");
        }
    }

    // Public list of a doctor's reviews, newest first. Page starts at 0; size is kept between 1 and 50.
    @Transactional(readOnly = true)
    public PageResponse<ReviewDto> findForDoctor(Long doctorId, Integer page, Integer size) {
        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor with id " + doctorId + " not found");
        }
        int pageNumber = page == null ? 0 : Math.max(0, page);
        int pageSize = size == null ? DEFAULT_PAGE_SIZE : Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        return PageResponse.from(reviewRepository
                .findByDoctorId(doctorId, PageRequest.of(pageNumber, pageSize, NEWEST_FIRST))
                .map(ReviewDto::from));
    }

    @Transactional(readOnly = true)
    public DoctorRating ratingFor(Long doctorId) {
        return ratingsFor(List.of(doctorId)).getOrDefault(doctorId, DoctorRating.NONE);
    }

    // One query for all the given doctors. Doctors without reviews are missing from the map
    // (callers use DoctorRating.NONE for them).
    @Transactional(readOnly = true)
    public Map<Long, DoctorRating> ratingsFor(Collection<Long> doctorIds) {
        Map<Long, DoctorRating> ratings = new HashMap<>();
        if (doctorIds.isEmpty()) {
            return ratings;
        }
        for (DoctorRatingStats stats : reviewRepository.findRatingStats(doctorIds)) {
            ratings.put(stats.doctorId(), toRating(stats.average(), stats.count()));
        }
        return ratings;
    }

    // The average is only shown from MIN_REVIEWS_FOR_RATING reviews up, rounded to one decimal.
    static DoctorRating toRating(Double average, long count) {
        if (count < MIN_REVIEWS_FOR_RATING || average == null) {
            return new DoctorRating(null, count);
        }
        double rounded = BigDecimal.valueOf(average).setScale(1, RoundingMode.HALF_UP).doubleValue();
        return new DoctorRating(rounded, count);
    }
}
