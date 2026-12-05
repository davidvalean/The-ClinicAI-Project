package com.clinic.backend.dto;

import com.clinic.backend.entity.ChatMessage;
import com.clinic.backend.entity.ChatRole;
import com.clinic.backend.entity.Specialty;

import java.time.LocalDateTime;

// One message of the AI chat, as returned by POST /api/ai/chat (the assistant's reply)
// and by GET /api/ai/history (every message of the conversation).
public record ChatMessageDto(
        Long id,
        ChatRole role,
        String content,
        Long recommendedSpecialtyId,
        String recommendedSpecialtyName,
        boolean urgent,
        LocalDateTime createdAt
) {
    public static ChatMessageDto from(ChatMessage message) {
        Specialty specialty = message.getRecommendedSpecialty();
        return new ChatMessageDto(
                message.getId(),
                message.getRole(),
                message.getContent(),
                specialty != null ? specialty.getId() : null,
                specialty != null ? specialty.getName() : null,
                message.isUrgent(),
                message.getCreatedAt()
        );
    }
}
