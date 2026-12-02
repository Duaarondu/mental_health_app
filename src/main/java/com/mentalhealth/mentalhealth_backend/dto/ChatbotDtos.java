package com.mentalhealth.mentalhealth_backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies for /api/chatbot. */
public final class ChatbotDtos {

    private ChatbotDtos() {
    }

    /** conversationId null = start a new chat. */
    public record ChatRequest(Integer conversationId, String content) {
    }

    public record ChatMessageDto(Integer id, String sender, String content, LocalDateTime createdAt) {
    }

    /** crisis = the message had crisis language: the app shows 988 / 911 and the support options. */
    public record ChatReplyDto(Integer conversationId, ChatMessageDto userMessage, ChatMessageDto reply,
            boolean crisis) {
    }

    public record ConversationSummaryDto(Integer id, String title, LocalDateTime startedAt,
            LocalDateTime lastMessageAt) {
    }

    /** crisis = a crisis message in the last 24 hours: the app keeps showing the 988 banner. */
    public record ConversationDto(Integer id, String title, List<ChatMessageDto> messages, boolean aiAvailable,
            boolean crisis) {
    }
}
