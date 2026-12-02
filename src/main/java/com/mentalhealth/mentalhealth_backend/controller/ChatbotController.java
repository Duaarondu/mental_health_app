package com.mentalhealth.mentalhealth_backend.controller;

import java.util.List;
import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.mentalhealth.mentalhealth_backend.chatbot.ChatbotService;
import com.mentalhealth.mentalhealth_backend.dto.ChatbotDtos.ChatReplyDto;
import com.mentalhealth.mentalhealth_backend.dto.ChatbotDtos.ChatRequest;
import com.mentalhealth.mentalhealth_backend.dto.ChatbotDtos.ConversationDto;
import com.mentalhealth.mentalhealth_backend.dto.ChatbotDtos.ConversationSummaryDto;
import com.mentalhealth.mentalhealth_backend.security.AppUserPrincipal;

/**
 * AI wellness assistant (patients only).
 *
 * GET    /api/chatbot/conversations        my chats, newest first
 * GET    /api/chatbot/conversations/{id}   one chat with its messages
 * POST   /api/chatbot/messages             {conversationId (null = new chat), content} -> reply
 * DELETE /api/chatbot/conversations/{id}   clear (delete) a chat
 */
@RestController
public class ChatbotController {

    private final ChatbotService chatbotService;

    public ChatbotController(ChatbotService chatbotService) {
        this.chatbotService = chatbotService;
    }

    @GetMapping("/api/chatbot/conversations")
    public List<ConversationSummaryDto> conversations(@AuthenticationPrincipal AppUserPrincipal principal) {
        return chatbotService.conversationsFor(principal.getUserId());
    }

    @GetMapping("/api/chatbot/conversations/{id}")
    public ConversationDto conversation(@AuthenticationPrincipal AppUserPrincipal principal, @PathVariable Integer id) {
        return chatbotService.conversation(principal.getUserId(), id);
    }

    @PostMapping("/api/chatbot/messages")
    public ChatReplyDto send(@AuthenticationPrincipal AppUserPrincipal principal, @RequestBody ChatRequest req) {
        return chatbotService.send(principal.getUserId(), req.conversationId(), req.content());
    }

    @DeleteMapping("/api/chatbot/conversations/{id}")
    public Map<String, Boolean> delete(@AuthenticationPrincipal AppUserPrincipal principal, @PathVariable Integer id) {
        chatbotService.delete(principal.getUserId(), id);
        return Map.of("deleted", true);
    }
}
