package com.clinic.backend.repository;

import com.clinic.backend.entity.ChatMessage;
import com.clinic.backend.entity.ChatRole;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    // Whole conversation of a user, oldest first (for GET /api/ai/history).
    @EntityGraph(attributePaths = "recommendedSpecialty")
    List<ChatMessage> findByUserIdOrderByCreatedAtAscIdAsc(Long userId);

    // The most recent messages of a user, newest first. The page size limits how many
    // previous messages are sent to the model as context.
    @Query("""
            SELECT m FROM ChatMessage m
            WHERE m.user.id = :userId
            ORDER BY m.createdAt DESC, m.id DESC
            """)
    List<ChatMessage> findRecent(@Param("userId") Long userId, Pageable pageable);

    // How many messages of one role a user has sent since a moment (used for the daily limit).
    long countByUserIdAndRoleAndCreatedAtGreaterThanEqual(Long userId, ChatRole role, LocalDateTime from);
}
