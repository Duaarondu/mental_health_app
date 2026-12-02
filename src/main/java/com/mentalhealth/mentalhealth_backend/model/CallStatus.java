package com.mentalhealth.mentalhealth_backend.model;

/** Must match CALL_SESSION.status ENUM('Initiated', 'Active', 'Ended', 'Missed', 'Failed') exactly. */
public enum CallStatus {
    /** Someone joined; waiting for the other person. */
    Initiated,
    /** Both people are in the call. */
    Active,
    /** Both people were in the call and everyone has left. */
    Ended,
    /** Only one person ever joined, and they left. */
    Missed,
    /** Could not connect. */
    Failed
}
