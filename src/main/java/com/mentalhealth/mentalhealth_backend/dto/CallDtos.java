package com.mentalhealth.mentalhealth_backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies for /api/calls. */
public final class CallDtos {

    private CallDtos() {
    }

    /**
     * After joining. role = "therapist" or "patient": the therapist's browser starts the connection.
     * otherConnectionId changes whenever the other person (re)joins, so the browser knows to reconnect.
     */
    public record JoinDto(
            Integer callId,
            String role,
            String otherName,
            boolean otherInCall,
            Integer otherConnectionId,
            Integer myConnectionId,
            List<IceServerDto> iceServers,
            LocalDateTime startsAt,
            LocalDateTime endsAt) {
    }

    /** What changed since the last check: whether the other person is in the call, and new signals. */
    public record StateDto(
            String status,
            boolean meInCall,
            boolean otherInCall,
            Integer otherConnectionId,
            List<SignalDto> signals) {
    }

    public record SignalDto(Integer id, String type, String payload) {
    }

    /** type = Offer, Answer, IceCandidate or Hangup; payload = the browser's WebRTC data (JSON text). */
    public record SignalRequest(String type, String payload) {
    }

    /** One STUN or TURN server for the browser's RTCPeerConnection. username/credential only for TURN. */
    public record IceServerDto(List<String> urls, String username, String credential) {
    }
}
