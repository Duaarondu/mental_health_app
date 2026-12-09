package com.mentalhealth.mentalhealth_backend.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Maps SESSION_NOTES: a therapist's clinical note for one session (one note per appointment).
 * The text is encrypted the same way as journal entries (see JournalCrypto).
 * Read by the patient's care team (any therapist who has a session with them) and by admins,
 * whose every view is written to ADMIN_ACTION_LOG. Patients can't see these.
 */
@Entity
@Table(name = "SESSION_NOTES")
public class SessionNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notesId")
    private Integer notesId;

    @OneToOne(optional = false)
    @JoinColumn(name = "appointmentId", nullable = false, unique = true)
    private Appointment appointment;

    /** The therapist who wrote it (always the appointment's therapist). */
    @ManyToOne(optional = false)
    @JoinColumn(name = "therapistId", nullable = false)
    private User therapist;

    @ManyToOne(optional = false)
    @JoinColumn(name = "clientId", nullable = false)
    private User client;

    /** AES-256-GCM ciphertext, never plain text. */
    @Column(name = "encryptedNotes", nullable = false, columnDefinition = "TEXT")
    private String encryptedNotes;

    @Column(name = "createdAt")
    private LocalDateTime createdAt;

    /** Null until the note is edited. */
    @Column(name = "updatedAt")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Integer getNotesId() { return notesId; }
    public Appointment getAppointment() { return appointment; }
    public void setAppointment(Appointment appointment) { this.appointment = appointment; }
    public User getTherapist() { return therapist; }
    public void setTherapist(User therapist) { this.therapist = therapist; }
    public User getClient() { return client; }
    public void setClient(User client) { this.client = client; }
    public String getEncryptedNotes() { return encryptedNotes; }
    public void setEncryptedNotes(String encryptedNotes) { this.encryptedNotes = encryptedNotes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
