package com.clinic.backend.service;

import com.clinic.backend.dto.AuthResponse;
import com.clinic.backend.dto.LoginRequest;
import com.clinic.backend.dto.RegisterRequest;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.DuplicateResourceException;
import com.clinic.backend.repository.UserRepository;
import com.clinic.backend.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final Clock clock;

    public AuthResponse register(RegisterRequest request) {
        AgePolicy.requireAdult(request.getBirthDate(), LocalDate.now(clock));
        String email = normalizeEmail(request.getEmail());
        if (userRepository.findByEmail(email).isPresent()) {
            throw new DuplicateResourceException("An account with email " + email + " already exists");
        }

        User user = new User();
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setEmail(email);
        user.setPhone(request.getPhone());
        user.setBirthDate(request.getBirthDate());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        // Self-registration always creates a patient; doctors and admins are created by an admin or the seeder.
        user.setRole(Role.PATIENT);
        user.setCreatedAt(LocalDateTime.now(clock));

        try {
            // saveAndFlush sends the INSERT now, so two registrations with the same email at the
            // same time are caught by the unique constraint here instead of failing later.
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("An account with email " + email + " already exists");
        }

        return AuthResponse.builder()
                .token(jwtService.generateToken(user))
                .build();
    }

    // A wrong email or password throws BadCredentialsException, which GlobalExceptionHandler turns into 401.
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.getEmail());
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.getPassword()));

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        return AuthResponse.builder()
                .token(jwtService.generateToken(user))
                .build();
    }

    // "  Ana.Pop@Mail.com " and "ana.pop@mail.com" are the same account.
    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
