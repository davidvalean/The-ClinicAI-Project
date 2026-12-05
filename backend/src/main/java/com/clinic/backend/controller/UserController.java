package com.clinic.backend.controller;

import com.clinic.backend.dto.UserDto;
import com.clinic.backend.entity.User;
import com.clinic.backend.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // Any logged-in user (patient, doctor or admin). The frontend calls it after login
    // to find out who is logged in and which pages to show for their role.
    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal User currentUser) {
        return userService.getCurrentUser(currentUser);
    }
}
