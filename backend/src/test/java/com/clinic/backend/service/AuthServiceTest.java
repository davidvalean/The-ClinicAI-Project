package com.clinic.backend.service;

import com.clinic.backend.dto.AuthResponse;
import com.clinic.backend.dto.LoginRequest;
import com.clinic.backend.dto.RegisterRequest;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.DuplicateResourceException;
import com.clinic.backend.repository.UserRepository;
import com.clinic.backend.security.JwtService;
import com.clinic.backend.exception.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Pure unit test: repository, encoder, JWT and authentication manager are mocks.
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private AuthenticationManager authenticationManager;

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    private AuthService authService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        authService = new AuthService(userRepository, passwordEncoder, jwtService, authenticationManager, fixedClock);
    }

    @Test
    void registerCreatesPatientWithHashedPasswordAndNormalizedEmail() {
        when(userRepository.findByEmail("ana.pop@test.local")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Secret123!")).thenReturn("hashed");
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");

        AuthResponse response = authService.register(request("  Ana.Pop@Test.LOCAL "));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("ana.pop@test.local");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.PATIENT);
        assertThat(saved.getValue().getPhone()).isEqualTo("0712345678");
        assertThat(saved.getValue().getCreatedAt()).isNotNull();
        assertThat(saved.getValue().getBirthDate()).isEqualTo(LocalDate.of(2000, 5, 1));
        assertThat(response.getToken()).isEqualTo("jwt-token");
    }

    @Test
    void patientWhoTurns18TodayCanRegister() {
        when(userRepository.findByEmail("ana.pop@test.local")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("hashed");

        authService.register(request("ana.pop@test.local", TODAY.minusYears(18)));

        verify(userRepository).saveAndFlush(any(User.class));
    }

    @Test
    void patientYoungerThan18IsRejected() {
        assertThatThrownBy(() -> authService.register(request("ana.pop@test.local", TODAY.minusYears(18).plusDays(1))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("You must be at least 18 years old");
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void birthDateInTheFutureOrTooOldIsRejected() {
        assertThatThrownBy(() -> authService.register(request("ana.pop@test.local", TODAY.plusDays(1))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Birth date cannot be in the future");
        assertThatThrownBy(() -> authService.register(request("ana.pop@test.local", LocalDate.of(1890, 1, 1))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Birth date is not valid");
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerWithExistingEmailIsRejected() {
        when(userRepository.findByEmail("ana.pop@test.local")).thenReturn(Optional.of(new User()));

        assertThatThrownBy(() -> authService.register(request("ana.pop@test.local")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerRaceOnUniqueEmailIsReportedAsDuplicate() {
        when(userRepository.findByEmail("ana.pop@test.local")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("hashed");
        when(userRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_email"));

        assertThatThrownBy(() -> authService.register(request("ana.pop@test.local")))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void loginAuthenticatesWithNormalizedEmail() {
        User user = new User();
        user.setEmail("ana.pop@test.local");
        when(userRepository.findByEmail("ana.pop@test.local")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        AuthResponse response = authService.login(new LoginRequest(" ANA.POP@test.local", "Secret123!"));

        ArgumentCaptor<UsernamePasswordAuthenticationToken> token =
                ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);
        verify(authenticationManager).authenticate(token.capture());
        assertThat(token.getValue().getPrincipal()).isEqualTo("ana.pop@test.local");
        assertThat(response.getToken()).isEqualTo("jwt-token");
    }

    @Test
    void loginWithWrongPasswordPropagatesBadCredentials() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana.pop@test.local", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
        verify(jwtService, never()).generateToken(any(User.class));
    }

    private static RegisterRequest request(String email) {
        return request(email, LocalDate.of(2000, 5, 1));
    }

    private static RegisterRequest request(String email, LocalDate birthDate) {
        return new RegisterRequest("Ana", "Pop", email, "Secret123!", "0712345678", birthDate);
    }
}
