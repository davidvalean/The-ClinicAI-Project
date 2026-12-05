package com.clinic.backend.controller;

import com.clinic.backend.dto.ChatMessageDto;
import com.clinic.backend.dto.ChatRequest;
import com.clinic.backend.entity.User;
import com.clinic.backend.service.AiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    // Sends the patient's message to the assistant and returns the assistant's reply.
    @PostMapping("/chat")
    @PreAuthorize("hasRole('PATIENT')")
    public ChatMessageDto chat(@Valid @RequestBody ChatRequest request,
                               @AuthenticationPrincipal User currentUser) {
        return aiService.chat(request.message(), currentUser);
    }

    // The whole conversation of the logged-in patient, oldest message first.
    @GetMapping("/history")
    @PreAuthorize("hasRole('PATIENT')")
    public List<ChatMessageDto> history(@AuthenticationPrincipal User currentUser) {
        return aiService.history(currentUser);
    }
}
