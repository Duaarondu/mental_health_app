package com.mentalhealth.mentalhealth_backend.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.NoteDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.NotedPatientDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.PatientNotesDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.PatientRowDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.SessionOptionDto;
import com.mentalhealth.mentalhealth_backend.model.Appointment;
import com.mentalhealth.mentalhealth_backend.model.AppointmentStatus;
import com.mentalhealth.mentalhealth_backend.model.SessionNote;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.AppointmentRepository;
import com.mentalhealth.mentalhealth_backend.repository.SessionNoteRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;

/**
 * Clinical notes (SESSION_NOTES): one note per session, written by that session's therapist.
 *
 * Who can read a patient's notes:
 * - their care team: every therapist who has a scheduled or completed session with them
 *   (a cancelled booking doesn't count);
 * - admins, through AdminService, which writes every view to ADMIN_ACTION_LOG.
 * Patients can't read them. Only the author can edit a note. The text is encrypted at rest.
 */
@Service
@Transactional
public class ClinicalNotesService {

    public static final int MAX_LENGTH = 10000;
    public static final String UNREADABLE = "(This note can't be opened.)";

    private static final Logger log = LoggerFactory.getLogger(ClinicalNotesService.class);

    private final SessionNoteRepository notes;
    private final AppointmentRepository appointments;
    private final UserRepository users;
    private final CrisisService crisisService;
    private final JournalCrypto crypto;
    private final ZoneId zone;

    public ClinicalNotesService(SessionNoteRepository notes, AppointmentRepository appointments,
            UserRepository users, CrisisService crisisService, JournalCrypto crypto,
            @Value("${app.time-zone:America/New_York}") String timeZone) {
        this.notes = notes;
        this.appointments = appointments;
        this.users = users;
        this.crisisService = crisisService;
        this.crypto = crypto;
        this.zone = ZoneId.of(timeZone);
    }

    // ---------- Therapists ----------

    /** The therapist's patients (anyone with a non-cancelled session with them). */
    @Transactional(readOnly = true)
    public List<PatientRowDto> myPatients(Integer therapistId) {
        LocalDateTime now = now();
        Map<Integer, List<Appointment>> byClient = new LinkedHashMap<>();
        for (Appointment a : appointments.findForTherapist(therapistId)) {
            if (a.getStatus() != AppointmentStatus.Cancelled) {
                byClient.computeIfAbsent(a.getClient().getUserId(), k -> new ArrayList<>()).add(a);
            }
        }
        return byClient.values().stream()
                .map(list -> {
                    User client = list.get(0).getClient();
                    LocalDateTime last = list.stream().map(Appointment::getScheduledTime)
                            .filter(t -> !t.isAfter(now)).max(Comparator.naturalOrder()).orElse(null);
                    LocalDateTime next = list.stream()
                            .filter(a -> a.getStatus() == AppointmentStatus.Scheduled)
                            .map(Appointment::getScheduledTime)
                            .filter(t -> t.isAfter(now)).min(Comparator.naturalOrder()).orElse(null);
                    return new PatientRowDto(client.getUserId(), client.getDisplayName(), last, next,
                            notes.findForClient(client.getUserId()).size(),
                            crisisService.isOpen(client.getUserId()));
                })
                .sorted(Comparator.comparing(PatientRowDto::clientName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** All notes about a patient from their whole care team. Only for therapists on that team. */
    @Transactional(readOnly = true)
    public PatientNotesDto notesForTherapist(Integer therapistId, Integer clientId) {
        requireCareTeam(therapistId, clientId);
        User client = users.findById(clientId).orElseThrow(() -> ApiException.notFound("Patient not found."));

        List<SessionOptionDto> mySessions = appointments.findForTherapist(therapistId).stream()
                .filter(a -> a.getClient().getUserId().equals(clientId))
                .filter(a -> a.getStatus() != AppointmentStatus.Cancelled)
                .sorted(Comparator.comparing(Appointment::getScheduledTime).reversed())
                .map(a -> new SessionOptionDto(a.getAppointmentId(), a.getScheduledTime(), a.getDuration(),
                        a.getStatus().name(), notes.findForAppointment(a.getAppointmentId()).isPresent()))
                .toList();

        return new PatientNotesDto(client.getUserId(), client.getDisplayName(),
                crisisService.isOpen(clientId), readAll(clientId, therapistId), mySessions);
    }

    /** Write or update the note for one of the therapist's own sessions. Empty text is refused. */
    public NoteDto save(Integer therapistId, Integer appointmentId, String content) {
        Appointment appt = appointments.findById(appointmentId == null ? -1 : appointmentId)
                .filter(a -> a.getTherapist().getUserId().equals(therapistId))
                .orElseThrow(() -> ApiException.notFound("Session not found."));
        if (appt.getStatus() == AppointmentStatus.Cancelled) {
            throw ApiException.badRequest("This session was cancelled, so it can't have notes.");
        }
        String text = content == null ? "" : content.strip();
        if (text.isEmpty()) {
            throw ApiException.badRequest("Write the note first.");
        }
        if (text.length() > MAX_LENGTH) {
            throw ApiException.badRequest("Notes can be up to " + MAX_LENGTH + " characters.");
        }

        SessionNote note = notes.findForAppointment(appointmentId).orElse(null);
        if (note == null) {
            note = new SessionNote();
            note.setAppointment(appt);
            note.setTherapist(appt.getTherapist());
            note.setClient(appt.getClient());
            note.setCreatedAt(now());
        } else {
            note.setUpdatedAt(now());
        }
        note.setEncryptedNotes(crypto.encrypt(text));
        return toDto(notes.save(note), therapistId);
    }

    // ---------- Admins (AdminService checks the admin and logs every view) ----------

    @Transactional(readOnly = true)
    public PatientNotesDto notesForAdmin(Integer clientId) {
        User client = users.findById(clientId == null ? -1 : clientId)
                .orElseThrow(() -> ApiException.notFound("Patient not found."));
        return new PatientNotesDto(client.getUserId(), client.getDisplayName(),
                crisisService.isOpen(clientId), readAll(clientId, null), List.of());
    }

    /** Patients who have notes, with counts. Doesn't decrypt anything. */
    @Transactional(readOnly = true)
    public List<NotedPatientDto> patientsWithNotes() {
        Map<Integer, List<SessionNote>> byClient = new LinkedHashMap<>();
        for (SessionNote n : notes.findAllNewestFirst()) {
            byClient.computeIfAbsent(n.getClient().getUserId(), k -> new ArrayList<>()).add(n);
        }
        return byClient.values().stream()
                .map(list -> {
                    User c = list.get(0).getClient();
                    LocalDateTime lastNote = list.stream()
                            .map(n -> n.getUpdatedAt() != null ? n.getUpdatedAt() : n.getCreatedAt())
                            .filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
                    return new NotedPatientDto(c.getUserId(), c.getDisplayName(), c.getUsername(), list.size(), lastNote);
                })
                .toList();
    }

    // ---------- helpers ----------

    private void requireCareTeam(Integer therapistId, Integer clientId) {
        if (clientId == null
                || !appointments.existsActiveBetween(clientId, therapistId, AppointmentStatus.Cancelled)) {
            throw ApiException.forbidden("You can only see notes for patients you have a session with.");
        }
    }

    private List<NoteDto> readAll(Integer clientId, Integer viewerId) {
        return notes.findForClient(clientId).stream().map(n -> toDto(n, viewerId)).toList();
    }

    private NoteDto toDto(SessionNote n, Integer viewerId) {
        String text;
        try {
            text = crypto.decrypt(n.getEncryptedNotes());
        } catch (IllegalStateException ex) {
            log.warn("Session note {} could not be decrypted", n.getNotesId());
            text = UNREADABLE;
        }
        Appointment a = n.getAppointment();
        return new NoteDto(n.getNotesId(), a.getAppointmentId(), a.getScheduledTime(), a.getDuration(),
                n.getTherapist().getUserId(), n.getTherapist().getDisplayName(),
                n.getTherapist().getUserId().equals(viewerId), text, n.getCreatedAt(), n.getUpdatedAt());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(zone).withNano(0);
    }
}
