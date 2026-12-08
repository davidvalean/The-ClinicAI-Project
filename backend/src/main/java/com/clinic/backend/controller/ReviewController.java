package com.clinic.backend.controller;

import com.clinic.backend.dto.CreateReviewRequest;
import com.clinic.backend.dto.ReviewDto;
import com.clinic.backend.entity.User;
import com.clinic.backend.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// The public list of a doctor's reviews is GET /api/doctors/{id}/reviews (in DoctorController).
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    // A patient reviews one of their own COMPLETED appointments, once.
    // Example body: { "appointmentId": 12, "rating": 5, "comment": "Very kind and clear." }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PATIENT')")
    public ReviewDto create(@Valid @RequestBody CreateReviewRequest request,
                            @AuthenticationPrincipal User currentUser) {
        return reviewService.create(request, currentUser);
    }
}
