package com.clinic.backend.dto;

import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.User;

import java.time.LocalDateTime;

// The logged-in user as the frontend sees it. Never contains the password hash.
// doctorId is set only for users with role DOCTOR, so the frontend can open the doctor's own profile.
public record UserDto(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        Role role,
        Long doctorId,
        LocalDateTime createdAt
) {

    public static UserDto from(User user, Long doctorId) {
        return new UserDto(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                doctorId,
                user.getCreatedAt()
        );
    }
}
