package com.mentalhealth.mentalhealth_backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.MessageDto;
import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.SendMessageRequest;
import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.ThreadDto;
import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.ThreadSummaryDto;
import com.mentalhealth.mentalhealth_backend.security.AppUserPrincipal;
import com.mentalhealth.mentalhealth_backend.service.MessageService;

/**
 * Follow-up messages between a patient and their therapist (signed-in users only).
 *
 * GET  /api/messages                 my conversations, newest first, with unread counts
 * GET  /api/messages/{otherUserId}   one conversation (marks the other person's messages as read)
 * POST /api/messages/{otherUserId}   {content}: send a message (therapists write first)
 */
@RestController
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping("/api/messages")
    public List<ThreadSummaryDto> threads(@AuthenticationPrincipal AppUserPrincipal principal) {
        return messageService.threadsFor(principal.getUserId());
    }

    @GetMapping("/api/messages/{otherUserId}")
    public ThreadDto thread(@AuthenticationPrincipal AppUserPrincipal principal, @PathVariable Integer otherUserId) {
        return messageService.thread(principal.getUserId(), otherUserId);
    }

    @PostMapping("/api/messages/{otherUserId}")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageDto send(@AuthenticationPrincipal AppUserPrincipal principal, @PathVariable Integer otherUserId,
            @RequestBody SendMessageRequest req) {
        return messageService.send(principal.getUserId(), otherUserId, req.content());
    }
}
