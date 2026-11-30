package com.mentalhealth.mentalhealth_backend.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Maps FOLLOW_UP_MESSAGE: one message in the private conversation between a patient (client)
 * and their therapist. The text is stored only encrypted (see JournalCrypto).
 */
@Entity
@Table(name = "FOLLOW_UP_MESSAGE")
public class FollowUpMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "messageId")
    private Integer messageId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "clientId", nullable = false)
    private User client;

    @ManyToOne(optional = false)
    @JoinColumn(name = "therapistId", nullable = false)
    private User therapist;

    @ManyToOne(optional = false)
    @JoinColumn(name = "senderId", nullable = false)
    private User sender;

    /** AES-256-GCM ciphertext, never plain text. */
    @Column(name = "encryptedContent", nullable = false, columnDefinition = "TEXT")
    private String encryptedContent;

    @Column(name = "sentAt")
    private LocalDateTime sentAt;

    /** When the other person opened it; null = unread. */
    @Column(name = "readAt")
    private LocalDateTime readAt;

    public Integer getMessageId() { return messageId; }
    public void setMessageId(Integer messageId) { this.messageId = messageId; }
    public User getClient() { return client; }
    public void setClient(User client) { this.client = client; }
    public User getTherapist() { return therapist; }
    public void setTherapist(User therapist) { this.therapist = therapist; }
    public User getSender() { return sender; }
    public void setSender(User sender) { this.sender = sender; }
    public String getEncryptedContent() { return encryptedContent; }
    public void setEncryptedContent(String encryptedContent) { this.encryptedContent = encryptedContent; }
    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
    public LocalDateTime getReadAt() { return readAt; }
    public void setReadAt(LocalDateTime readAt) { this.readAt = readAt; }
}
