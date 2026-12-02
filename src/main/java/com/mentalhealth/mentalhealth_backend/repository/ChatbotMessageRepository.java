package com.mentalhealth.mentalhealth_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mentalhealth.mentalhealth_backend.model.ChatbotMessage;

public interface ChatbotMessageRepository extends JpaRepository<ChatbotMessage, Integer> {

    /** One chat, oldest first. */
    @Query("select m from ChatbotMessage m where m.conversation.conversationId = :conversationId order by m.createdAt, m.messageId")
    List<ChatbotMessage> findForConversation(@Param("conversationId") Integer conversationId);

    @Modifying
    @Query("delete from ChatbotMessage m where m.conversation.conversationId = :conversationId")
    void deleteForConversation(@Param("conversationId") Integer conversationId);

    @Modifying
    @Query("delete from ChatbotMessage m where m.conversation.conversationId in"
            + " (select c.conversationId from ChatbotConversation c where c.expiresAt <= :now)")
    void deleteForExpiredConversations(@Param("now") java.time.LocalDateTime now);
}
