package com.clinic.backend.dto;

import com.clinic.backend.entity.Review;
import com.clinic.backend.entity.User;

import java.time.LocalDateTime;
import java.util.Locale;

// A review as shown publicly on the doctor's page. On purpose it holds no email, no patient id
// and no full last name: only the first name and the initial of the last name (e.g. "Ana P.").
public record ReviewDto(
        Long id,
        int rating,
        String comment,
        LocalDateTime createdAt,
        String patientName
) {

    public static ReviewDto from(Review review) {
        return new ReviewDto(
                review.getId(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt(),
                shortName(review.getPatient())
        );
    }

    static String shortName(User patient) {
        String firstName = patient.getFirstName() == null ? "" : patient.getFirstName().trim();
        String lastName = patient.getLastName() == null ? "" : patient.getLastName().trim();
        if (lastName.isEmpty()) {
            return firstName;
        }
        String initial = lastName.substring(0, lastName.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
        return firstName.isEmpty() ? initial + "." : firstName + " " + initial + ".";
    }
}
