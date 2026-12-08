package com.clinic.backend.dto;

// Raw review statistics of one doctor, computed by the database (AVG and COUNT).
// Not sent to the frontend as is: ReviewService turns it into a DoctorRating.
public record DoctorRatingStats(
        Long doctorId,
        Double average,
        Long count
) {
}
