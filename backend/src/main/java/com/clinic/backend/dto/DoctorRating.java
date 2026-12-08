package com.clinic.backend.dto;

// The rating shown next to a doctor. averageRating is rounded to one decimal and is null
// while the doctor has fewer reviews than ReviewService.MIN_REVIEWS_FOR_RATING.
public record DoctorRating(
        Double averageRating,
        long reviewCount
) {
    public static final DoctorRating NONE = new DoctorRating(null, 0);
}
