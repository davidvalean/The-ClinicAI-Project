package com.clinic.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "chat_messages",
        indexes = @Index(name = "idx_chat_messages_user_created", columnList = "user_id, created_at")
)
@Getter
@Setter
@NoArgsConstructor
public class ChatMessage {

    public static final int MAX_CONTENT_LENGTH = 4000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The patient the conversation belongs to (for both USER and ASSISTANT messages).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatRole role;

    @Column(nullable = false, length = MAX_CONTENT_LENGTH)
    private String content;

    // Only set on ASSISTANT messages that recommend a specialty.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recommended_specialty_id")
    private Specialty recommendedSpecialty;

    // Only true on ASSISTANT messages that told the patient to call 112.
    // Stored so the history can show the emergency banner again.
    @Column(nullable = false)
    private boolean urgent;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
