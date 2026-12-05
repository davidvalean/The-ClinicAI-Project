package com.clinic.backend.service;

import com.clinic.backend.dto.UserDto;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.User;
import com.clinic.backend.exception.ResourceNotFoundException;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;

    // Reads the user again from the database, so the answer reflects the latest saved data
    // and not the copy that was loaded when the request was authenticated.
    @Transactional(readOnly = true)
    public UserDto getCurrentUser(User currentUser) {
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + currentUser.getId() + " not found"));

        Long doctorId = user.getRole() == Role.DOCTOR
                ? doctorRepository.findByUserId(user.getId()).map(Doctor::getId).orElse(null)
                : null;

        return UserDto.from(user, doctorId);
    }
}
