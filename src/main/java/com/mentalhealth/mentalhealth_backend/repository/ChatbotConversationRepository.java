package com.mentalhealth.mentalhealth_backend.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mentalhealth.mentalhealth_backend.model.ChatbotConversation;

public interface ChatbotConversationRepository extends JpaRepository<ChatbotConversation, Integer> {

    /** This user's chats that haven't expired, newest first. */
    @Query("select c from ChatbotConversation c where c.user.userId = :userId and c.expiresAt > :now"
            + " and (c.isArchived = false or c.isArchived is null) order by c.lastMessageAt desc, c.conversationId desc")
    List<ChatbotConversation> findActiveFor(@Param("userId") Integer userId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("delete from ChatbotConversation c where c.expiresAt <= :now")
    int deleteExpired(@Param("now") LocalDateTime now);
}
