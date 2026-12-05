package com.clinic.backend.service;

import com.clinic.backend.dto.DoctorDto;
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
import java.util.Comparator;
import java.util.List;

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
    private final Clock clock;

    // Doctors of the specialty that have at least one free slot in the next 7 days (today included),
    // the one with the earliest free slot first. Each doctor comes with up to 3 of their first free slots.
    @Transactional(readOnly = true)
    public List<RecommendedDoctorDto> findAvailableDoctors(Long specialtyId, Integer limit) {
        if (!specialtyRepository.existsById(specialtyId)) {
            throw new ResourceNotFoundException("Specialty with id " + specialtyId + " not found");
        }
        int maxDoctors = limit == null ? DEFAULT_LIMIT : Math.max(1, Math.min(limit, MAX_LIMIT));
        LocalDate today = LocalDate.now(clock);

        List<RecommendedDoctorDto> available = new ArrayList<>();
        for (Doctor doctor : doctorRepository.findBySpecialtyId(specialtyId, Sort.by("id"))) {
            List<TimeSlotDto> slots = firstFreeSlots(doctor.getId(), today);
            if (!slots.isEmpty()) {
                available.add(new RecommendedDoctorDto(DoctorDto.from(doctor), slots));
            }
        }

        return available.stream()
                .sorted(Comparator.comparing(d -> d.freeSlots().get(0).startTime()))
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
