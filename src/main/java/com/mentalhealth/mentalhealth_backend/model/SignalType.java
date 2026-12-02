package com.mentalhealth.mentalhealth_backend.model;

/** Must match CALL_SIGNAL.signalType ENUM('Offer', 'Answer', 'IceCandidate', 'Hangup') exactly. */
public enum SignalType {
    /** The therapist's browser describes the call it wants to set up (WebRTC SDP offer). */
    Offer,
    /** The patient's browser accepts it (SDP answer). */
    Answer,
    /** A possible network route between the two browsers. */
    IceCandidate,
    /** The other person left. */
    Hangup
}
