package com.mentalhealth.mentalhealth_backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies for clinical (session) notes. Never sent to patients. */
public final class NoteDtos {

    private NoteDtos() {
    }

    public record SaveNoteRequest(String content) {
    }

    /** mine = written by the therapist who is asking (only they can edit it). */
    public record NoteDto(
            Integer id,
            Integer appointmentId,
            LocalDateTime sessionTime,
            Integer sessionLength,
            Integer authorId,
            String authorName,
            boolean mine,
            String content,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    }

    /** One of the asking therapist's own sessions with this patient, so they can write its note. */
    public record SessionOptionDto(Integer appointmentId, LocalDateTime scheduledTime, Integer duration,
            String status, boolean hasNote) {
    }

    /** A patient's notes, as their care team (or an admin) sees them. */
    public record PatientNotesDto(
            Integer clientId,
            String clientName,
            boolean crisisOpen,
            List<NoteDto> notes,
            List<SessionOptionDto> mySessions) {
    }

    /** A row in the therapist's "My patients" list. */
    public record PatientRowDto(
            Integer clientId,
            String clientName,
            LocalDateTime lastSession,
            LocalDateTime nextSession,
            int noteCount,
            boolean crisisOpen) {
    }

    /** A row in the admin's list of patients who have notes. Counts only: reading them is logged separately. */
    public record NotedPatientDto(Integer clientId, String clientName, String username, int noteCount,
            LocalDateTime lastNoteAt) {
    }
}
