package com.clinic.backend.service;

import com.clinic.backend.dto.DoctorAdminDto;
import com.clinic.backend.dto.DoctorCreateRequest;
import com.clinic.backend.dto.DoctorDto;
import com.clinic.backend.dto.DoctorProfileDto;
import com.clinic.backend.dto.DoctorRating;
import com.clinic.backend.dto.DoctorScheduleRequest;
import com.clinic.backend.dto.DoctorUpdateRequest;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.DuplicateResourceException;
import com.clinic.backend.exception.ResourceNotFoundException;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.SpecialtyRepository;
import com.clinic.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DoctorService {

    private static final Sort BY_NAME = Sort.by("user.lastName", "user.firstName");

    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ReviewService reviewService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<DoctorDto> findAll(Long specialtyId) {
        List<Doctor> doctors = specialtyId == null
                ? doctorRepository.findAll(BY_NAME)
                : doctorRepository.findBySpecialtyId(specialtyId, BY_NAME);
        // One query for the ratings of all listed doctors.
        Map<Long, DoctorRating> ratings = reviewService.ratingsFor(doctors.stream().map(Doctor::getId).toList());
        LocalDate today = LocalDate.now(clock);
        return doctors.stream()
                .map(doctor -> DoctorDto.from(doctor, ratings.getOrDefault(doctor.getId(), DoctorRating.NONE), today))
                .toList();
    }

    @Transactional(readOnly = true)
    public DoctorProfileDto findById(Long id) {
        return toProfile(getOrThrow(id));
    }

    // Everything the admin edit form needs, including the full birth date (not public).
    @Transactional(readOnly = true)
    public DoctorAdminDto findForAdmin(Long id) {
        return DoctorAdminDto.from(getOrThrow(id));
    }

    @Transactional
    public DoctorProfileDto create(DoctorCreateRequest request) {
        AgePolicy.requireAdult(request.birthDate(), LocalDate.now(clock));
        // Same normalization as patient registration: "Ana@Clinic.ro " and "ana@clinic.ro" are one account.
        String email = AuthService.normalizeEmail(request.email());
        if (userRepository.findByEmail(email).isPresent()) {
            throw duplicateEmail(email);
        }

        User user = new User();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(request.phone());
        user.setBirthDate(request.birthDate());
        user.setRole(Role.DOCTOR);
        user.setCreatedAt(LocalDateTime.now(clock));

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(getSpecialtyOrThrow(request.specialtyId()));
        doctor.setBio(request.bio());
        doctor.setGender(request.gender());
        if (request.schedule() != null) {
            addSchedule(doctor, request.schedule());
        }

        try {
            // saveAndFlush sends the INSERT now, so two requests with the same email at the
            // same time are caught by the unique constraint here.
            return toProfile(doctorRepository.saveAndFlush(doctor));
        } catch (DataIntegrityViolationException ex) {
            throw duplicateEmail(email);
        }
    }

    @Transactional
    public DoctorProfileDto update(Long id, DoctorUpdateRequest request) {
        AgePolicy.requireAdult(request.birthDate(), LocalDate.now(clock));
        Doctor doctor = getOrThrow(id);

        User user = doctor.getUser();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(request.phone());
        user.setBirthDate(request.birthDate());
        doctor.setSpecialty(getSpecialtyOrThrow(request.specialtyId()));
        doctor.setBio(request.bio());
        doctor.setGender(request.gender());

        if (request.schedule() != null) {
            doctor.getSchedules().clear();
            // Hibernate runs INSERTs before DELETEs, so without this flush the new rows
            // would collide with the old ones on the (doctor_id, day_of_week) constraint.
            doctorRepository.flush();
            addSchedule(doctor, request.schedule());
        }

        return toProfile(doctorRepository.save(doctor));
    }

    private void addSchedule(Doctor doctor, List<DoctorScheduleRequest> schedule) {
        Set<DayOfWeek> seenDays = EnumSet.noneOf(DayOfWeek.class);
        for (DoctorScheduleRequest entry : schedule) {
            if (!seenDays.add(entry.dayOfWeek())) {
                throw new DuplicateResourceException("Schedule contains " + entry.dayOfWeek() + " more than once");
            }
            doctor.addSchedule(entry.dayOfWeek(), entry.startTime(), entry.endTime());
        }
    }

    private DoctorProfileDto toProfile(Doctor doctor) {
        return DoctorProfileDto.from(doctor, reviewService.ratingFor(doctor.getId()), LocalDate.now(clock));
    }

    private static DuplicateResourceException duplicateEmail(String email) {
        return new DuplicateResourceException("Email \"" + email + "\" is already used");
    }

    private Doctor getOrThrow(Long id) {
        return doctorRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor with id " + id + " not found"));
    }

    private Specialty getSpecialtyOrThrow(Long id) {
        return specialtyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Specialty with id " + id + " not found"));
    }
}
