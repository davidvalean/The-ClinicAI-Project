package com.clinic.backend.controller;

import com.clinic.backend.dto.RecommendedDoctorDto;
import com.clinic.backend.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    // Any logged-in user. Used by the AI chat page: for the specialty the assistant recommended,
    // show the doctors with free slots in the next 7 days (default 3 doctors, at most 10).
    // Example: GET /api/recommendations/doctors?specialtyId=2&limit=3
    @GetMapping("/doctors")
    public List<RecommendedDoctorDto> availableDoctors(@RequestParam Long specialtyId,
                                                       @RequestParam(required = false) Integer limit) {
        return recommendationService.findAvailableDoctors(specialtyId, limit);
    }
}
