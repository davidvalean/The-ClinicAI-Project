package com.clinic.backend.controller;

import com.clinic.backend.dto.DoctorAdminDto;
import com.clinic.backend.dto.DoctorCreateRequest;
import com.clinic.backend.dto.DoctorDto;
import com.clinic.backend.dto.DoctorProfileDto;
import com.clinic.backend.dto.DoctorUpdateRequest;
import com.clinic.backend.dto.PageResponse;
import com.clinic.backend.dto.ReviewDto;
import com.clinic.backend.dto.TimeSlotDto;
import com.clinic.backend.service.AppointmentService;
import com.clinic.backend.service.DoctorService;
import com.clinic.backend.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
public class DoctorController {

    private final DoctorService doctorService;
    private final AppointmentService appointmentService;
    private final ReviewService reviewService;

    @GetMapping
    public List<DoctorDto> findAll(@RequestParam(required = false) Long specialtyId) {
        return doctorService.findAll(specialtyId);
    }

    @GetMapping("/{id}")
    public DoctorProfileDto findById(@PathVariable Long id) {
        return doctorService.findById(id);
    }

    // Admin only: the data of the "Edit doctor" form, including the full birth date.
    @GetMapping("/{id}/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public DoctorAdminDto findForAdmin(@PathVariable Long id) {
        return doctorService.findForAdmin(id);
    }

    @GetMapping("/{id}/slots")
    @PreAuthorize("isAuthenticated()")
    public List<TimeSlotDto> findFreeSlots(@PathVariable Long id,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.findFreeSlots(id, date);
    }

    // Public. Newest first, 10 per page by default (page starts at 0, size at most 50).
    // Only the patient's first name and last-name initial are shown, never the email.
    // Example: GET /api/doctors/3/reviews?page=0&size=10
    @GetMapping("/{id}/reviews")
    public PageResponse<ReviewDto> findReviews(@PathVariable Long id,
                                               @RequestParam(required = false) Integer page,
                                               @RequestParam(required = false) Integer size) {
        return reviewService.findForDoctor(id, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public DoctorProfileDto create(@Valid @RequestBody DoctorCreateRequest request) {
        return doctorService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public DoctorProfileDto update(@PathVariable Long id, @Valid @RequestBody DoctorUpdateRequest request) {
        return doctorService.update(id, request);
    }
}
