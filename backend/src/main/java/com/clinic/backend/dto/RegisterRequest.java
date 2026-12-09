package com.clinic.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RegisterRequest {

    @NotBlank(message = "First name is required")
    @Size(max = 50, message = "First name must have at most 50 characters")
    private String firstName;

    @NotBlank(message = "Last name is required")
    @Size(max = 50, message = "Last name must have at most 50 characters")
    private String lastName;

    @NotBlank(message = "Email is required")
    @Email(message = "Email is not valid")
    @Size(max = 100, message = "Email must have at most 100 characters")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must have between 8 and 100 characters")
    private String password;

    // Optional. Digits only, with an optional leading "+", e.g. 0712345678 or +40712345678.
    @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Phone must have 10-15 digits, optionally starting with +")
    private String phone;

    // "2001-04-23". The patient must be at least 18 years old (checked in AuthService).
    @NotNull(message = "Birth date is required")
    private LocalDate birthDate;
}
