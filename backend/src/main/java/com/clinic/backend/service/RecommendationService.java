package com.clinic.backend.service;

import com.clinic.backend.dto.DoctorDto;
import com.clinic.backend.dto.DoctorRating;
import com.clinic.backend.dto.RecommendedDoctorDto;
import com.clinic.backend.dto.TimeSlotDto;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.exception.ResourceNotFoundException;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.SpecialtyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

// After the AI assistant recommends a specialty, this finds the doctors of that specialty
// who can see the patient soonest, using the same free-slot logic as booking.
@Service
@RequiredArgsConstructor
public class RecommendationService {

    static final int DAYS_AHEAD = 7;
    static final int SLOTS_PER_DOCTOR = 3;
    static final int DEFAULT_LIMIT = 3;
    static final int MAX_LIMIT = 10;

    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final AppointmentService appointmentService;
    private final ReviewService reviewService;
    private final Clock clock;

    // Rated doctors first (at least ReviewService.MIN_REVIEWS_FOR_RATING reviews), best average first;
    // then the doctors without a shown rating. Ties are broken by the earliest free slot, and finally
    // by the doctor id, so the order is always the same.
    // averageRating is the rounded value shown to the patient, so two doctors that both show 4.7 tie.
    static final Comparator<RecommendedDoctorDto> RECOMMENDATION_ORDER = Comparator
            .comparing((RecommendedDoctorDto d) -> d.doctor().averageRating(),
                    Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(d -> d.freeSlots().get(0).startTime())
            .thenComparing(d -> d.doctor().id());

    // Doctors of the specialty that have at least one free slot in the next 7 days (today included),
    // in RECOMMENDATION_ORDER. Each doctor comes with up to 3 of their first free slots.
    @Transactional(readOnly = true)
    public List<RecommendedDoctorDto> findAvailableDoctors(Long specialtyId, Integer limit) {
        if (!specialtyRepository.existsById(specialtyId)) {
            throw new ResourceNotFoundException("Specialty with id " + specialtyId + " not found");
        }
        int maxDoctors = limit == null ? DEFAULT_LIMIT : Math.max(1, Math.min(limit, MAX_LIMIT));
        LocalDate today = LocalDate.now(clock);

        Map<Doctor, List<TimeSlotDto>> available = new LinkedHashMap<>();
        for (Doctor doctor : doctorRepository.findBySpecialtyId(specialtyId, Sort.by("id"))) {
            List<TimeSlotDto> slots = firstFreeSlots(doctor.getId(), today);
            if (!slots.isEmpty()) {
                available.put(doctor, slots);
            }
        }

        // One query for the ratings of all available doctors.
        Map<Long, DoctorRating> ratings = reviewService.ratingsFor(
                available.keySet().stream().map(Doctor::getId).toList());

        return available.entrySet().stream()
                .map(entry -> new RecommendedDoctorDto(
                        DoctorDto.from(entry.getKey(), ratings.getOrDefault(entry.getKey().getId(), DoctorRating.NONE), today),
                        entry.getValue()))
                .sorted(RECOMMENDATION_ORDER)
                .limit(maxDoctors)
                .toList();
    }

    // Walks day by day from today and stops as soon as it has enough slots.
    private List<TimeSlotDto> firstFreeSlots(Long doctorId, LocalDate today) {
        List<TimeSlotDto> slots = new ArrayList<>();
        for (int day = 0; day < DAYS_AHEAD && slots.size() < SLOTS_PER_DOCTOR; day++) {
            slots.addAll(appointmentService.findFreeSlots(doctorId, today.plusDays(day)));
        }
        return slots.size() > SLOTS_PER_DOCTOR ? List.copyOf(slots.subList(0, SLOTS_PER_DOCTOR)) : slots;
    }
}
