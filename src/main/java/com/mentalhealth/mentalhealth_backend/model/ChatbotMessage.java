package com.mentalhealth.mentalhealth_backend.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Maps CHATBOT_MESSAGE. The text is stored only encrypted (see JournalCrypto). */
@Entity
@Table(name = "CHATBOT_MESSAGE")
public class ChatbotMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "messageId")
    private Integer messageId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "conversationId", nullable = false)
    private ChatbotConversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender", nullable = false)
    private ChatSender sender;

    /** AES-256-GCM ciphertext, never plain text. */
    @Column(name = "encryptedContent", nullable = false, columnDefinition = "TEXT")
    private String encryptedContent;

    /** True when the user's message contained crisis language and we showed 988 / 911. */
    @Column(name = "flaggedCrisis", nullable = false)
    private Boolean flaggedCrisis = false;

    @Column(name = "createdAt")
    private LocalDateTime createdAt;

    public Integer getMessageId() { return messageId; }
    public void setMessageId(Integer messageId) { this.messageId = messageId; }
    public ChatbotConversation getConversation() { return conversation; }
    public void setConversation(ChatbotConversation conversation) { this.conversation = conversation; }
    public ChatSender getSender() { return sender; }
    public void setSender(ChatSender sender) { this.sender = sender; }
    public String getEncryptedContent() { return encryptedContent; }
    public void setEncryptedContent(String encryptedContent) { this.encryptedContent = encryptedContent; }
    public Boolean getFlaggedCrisis() { return flaggedCrisis; }
    public void setFlaggedCrisis(Boolean flaggedCrisis) { this.flaggedCrisis = flaggedCrisis; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
