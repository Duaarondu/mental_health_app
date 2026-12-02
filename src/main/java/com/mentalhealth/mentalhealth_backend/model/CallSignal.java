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

/**
 * Maps CALL_SIGNAL: a short-lived message that helps the two browsers connect to each other
 * (WebRTC signaling). Deleted a few minutes after it expires. The call audio itself never
 * passes through our server: it goes directly between the browsers, encrypted.
 */
@Entity
@Table(name = "CALL_SIGNAL")
public class CallSignal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "signalId")
    private Integer signalId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "callSessionId", nullable = false)
    private CallSession callSession;

    @Column(name = "senderUserId", nullable = false)
    private Integer senderUserId;

    @Column(name = "recipientUserId", nullable = false)
    private Integer recipientUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "signalType", nullable = false)
    private SignalType signalType;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "createdAt")
    private LocalDateTime createdAt;

    @Column(name = "expiresAt", nullable = false)
    private LocalDateTime expiresAt;

    public Integer getSignalId() { return signalId; }
    public CallSession getCallSession() { return callSession; }
    public void setCallSession(CallSession callSession) { this.callSession = callSession; }
    public Integer getSenderUserId() { return senderUserId; }
    public void setSenderUserId(Integer senderUserId) { this.senderUserId = senderUserId; }
    public Integer getRecipientUserId() { return recipientUserId; }
    public void setRecipientUserId(Integer recipientUserId) { this.recipientUserId = recipientUserId; }
    public SignalType getSignalType() { return signalType; }
    public void setSignalType(SignalType signalType) { this.signalType = signalType; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
}
