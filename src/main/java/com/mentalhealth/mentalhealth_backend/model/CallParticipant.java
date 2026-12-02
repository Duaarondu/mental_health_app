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

/** Maps CALL_PARTICIPANT: one row each time someone joins a call. leftAt = null while they're in it. */
@Entity
@Table(name = "CALL_PARTICIPANT")
public class CallParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "participantId")
    private Integer participantId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "callSessionId", nullable = false)
    private CallSession callSession;

    @ManyToOne(optional = false)
    @JoinColumn(name = "userId", nullable = false)
    private User user;

    @Column(name = "joinedAt")
    private LocalDateTime joinedAt;

    @Column(name = "leftAt")
    private LocalDateTime leftAt;

    public Integer getParticipantId() { return participantId; }
    public CallSession getCallSession() { return callSession; }
    public void setCallSession(CallSession callSession) { this.callSession = callSession; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public LocalDateTime getJoinedAt() { return joinedAt; }
    public void setJoinedAt(LocalDateTime joinedAt) { this.joinedAt = joinedAt; }
    public LocalDateTime getLeftAt() { return leftAt; }
    public void setLeftAt(LocalDateTime leftAt) { this.leftAt = leftAt; }
}
