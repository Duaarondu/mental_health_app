package com.mentalhealth.mentalhealth_backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies for /api/messages. */
public final class MessageDtos {

    private MessageDtos() {
    }

    public record SendMessageRequest(String content) {
    }

    /** fromMe is from the point of view of whoever is asking. */
    public record MessageDto(Integer id, boolean fromMe, String senderName, String content, LocalDateTime sentAt) {
    }

    /** One row in "my conversations". otherUserId is the patient (for therapists) or therapist (for patients). */
    public record ThreadSummaryDto(Integer otherUserId, String otherName, String lastMessage, boolean lastFromMe,
            LocalDateTime lastAt, int unread) {
    }

    /** A whole conversation. canReply = false when the person can't send right now (and why, in replyNote). */
    public record ThreadDto(Integer otherUserId, String otherName, boolean canReply, String replyNote,
            List<MessageDto> messages) {
    }
}
