package com.mentalhealth.mentalhealth_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.LogEntryDto;
import com.mentalhealth.mentalhealth_backend.dto.AuthRequests.RegisterRequest;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.NoteDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.NotedPatientDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.PatientNotesDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.PatientRowDto;
import com.mentalhealth.mentalhealth_backend.model.Appointment;
import com.mentalhealth.mentalhealth_backend.model.Role;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.SessionNoteRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.service.AdminService;
import com.mentalhealth.mentalhealth_backend.service.ApiException;
import com.mentalhealth.mentalhealth_backend.service.AppointmentService;
import com.mentalhealth.mentalhealth_backend.service.AuthService;
import com.mentalhealth.mentalhealth_backend.service.ClinicalNotesService;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ClinicalNotesTests {

    @Autowired ClinicalNotesService notesService;
    @Autowired AdminService adminService;
    @Autowired AuthService authService;
    @Autowired AppointmentService appointmentService;
    @Autowired UserRepository userRepository;
    @Autowired SessionNoteRepository noteRepository;
    @Autowired PasswordEncoder passwordEncoder;

    User patient;
    User otherPatient;
    User therapist;
    User secondTherapist;
    User outsideTherapist;
    User admin;
    Appointment session;
    LocalDateTime nextWeek;

    @BeforeEach
    void setUp() {
        patient = authService.register(new RegisterRequest("notepatient", "password123", "Pat", "Ient", "patient", null));
        otherPatient = authService.register(new RegisterRequest("notepatient2", "password123", "Oth", "Er", "patient", null));
        therapist = verifiedTherapist("notether1", "Terry");
        secondTherapist = verifiedTherapist("notether2", "Sam");
        outsideTherapist = verifiedTherapist("notether3", "Olive");
        admin = new User();
        admin.setUsername("noteadmin");
        admin.setPasswordHash(passwordEncoder.encode("admin-password-123"));
        admin.setFirstName("Ada");
        admin.setLastName("Min");
        admin.setRole(Role.ADMIN);
        admin.setIsVerified(true);
        admin = userRepository.save(admin);

        nextWeek = LocalDateTime.now().plusDays(7).withHour(15).withMinute(0).withSecond(0).withNano(0);
        session = appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeek, 50);
    }

    private User verifiedTherapist(String username, String first) {
        User t = authService.register(new RegisterRequest(username, "password123", first, "Ther", "therapist", "Anxiety"));
        t.setIsVerified(true);
        return userRepository.save(t);
    }

    @Test
    void aTherapistCanWriteANoteForTheirSessionAndItIsEncrypted() {
        NoteDto note = notesService.save(therapist.getUserId(), session.getAppointmentId(), "  Discussed sleep routine.  ");

        assertEquals("Discussed sleep routine.", note.content());
        assertTrue(note.mine());
        assertNull(note.updatedAt());
        String stored = noteRepository.findById(note.id()).orElseThrow().getEncryptedNotes();
        assertTrue(stored.startsWith("v1:"));
        assertFalse(stored.contains("sleep"));
    }

    @Test
    void savingAgainUpdatesTheSameNote() {
        NoteDto first = notesService.save(therapist.getUserId(), session.getAppointmentId(), "First draft");
        NoteDto second = notesService.save(therapist.getUserId(), session.getAppointmentId(), "Final version");

        assertEquals(first.id(), second.id());
        assertEquals("Final version", second.content());
        assertNotNull(second.updatedAt());
        assertEquals(1, noteRepository.findForClient(patient.getUserId()).size());
    }

    @Test
    void onlyTheSessionsTherapistCanWriteItsNote() {
        // another therapist, even one on the care team, can't write (or overwrite) this session's note
        appointmentService.book(patient.getUserId(), secondTherapist.getUserId(), nextWeek.plusDays(1), 50);
        ApiException e = assertThrows(ApiException.class,
                () -> notesService.save(secondTherapist.getUserId(), session.getAppointmentId(), "Not mine"));
        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    void emptyTooLongAndCancelledAreRefused() {
        assertThrows(ApiException.class, () -> notesService.save(therapist.getUserId(), session.getAppointmentId(), "   "));
        String tooLong = "a".repeat(ClinicalNotesService.MAX_LENGTH + 1);
        assertThrows(ApiException.class, () -> notesService.save(therapist.getUserId(), session.getAppointmentId(), tooLong));

        appointmentService.cancel(patient.getUserId(), session.getAppointmentId());
        assertThrows(ApiException.class, () -> notesService.save(therapist.getUserId(), session.getAppointmentId(), "Note"));
    }

    @Test
    void theWholeCareTeamCanReadButOnlyTheAuthorOwnsIt() {
        notesService.save(therapist.getUserId(), session.getAppointmentId(), "Working on breathing exercises.");
        appointmentService.book(patient.getUserId(), secondTherapist.getUserId(), nextWeek.plusDays(1), 50);

        PatientNotesDto seen = notesService.notesForTherapist(secondTherapist.getUserId(), patient.getUserId());
        assertEquals(1, seen.notes().size());
        assertEquals("Working on breathing exercises.", seen.notes().get(0).content());
        assertEquals(therapist.getUserId(), seen.notes().get(0).authorId());
        assertFalse(seen.notes().get(0).mine());
        // and they see their own session with the patient, ready for a note
        assertEquals(1, seen.mySessions().size());
        assertFalse(seen.mySessions().get(0).hasNote());
    }

    @Test
    void therapistsOutsideTheCareTeamCantRead() {
        notesService.save(therapist.getUserId(), session.getAppointmentId(), "Private clinical detail");

        ApiException e = assertThrows(ApiException.class,
                () -> notesService.notesForTherapist(outsideTherapist.getUserId(), patient.getUserId()));
        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }

    @Test
    void aCancelledBookingDoesntPutYouOnTheCareTeam() {
        Appointment cancelled = appointmentService.book(patient.getUserId(), outsideTherapist.getUserId(), nextWeek.plusDays(2), 50);
        appointmentService.cancel(patient.getUserId(), cancelled.getAppointmentId());

        assertThrows(ApiException.class,
                () -> notesService.notesForTherapist(outsideTherapist.getUserId(), patient.getUserId()));
    }

    @Test
    void myPatientsListsEachPatientOnceWithNoteCounts() {
        notesService.save(therapist.getUserId(), session.getAppointmentId(), "Note one");
        appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeek.plusDays(1), 50);
        appointmentService.book(otherPatient.getUserId(), therapist.getUserId(), nextWeek.plusDays(2), 50);

        List<PatientRowDto> rows = notesService.myPatients(therapist.getUserId());
        assertEquals(2, rows.size());
        PatientRowDto pat = rows.stream().filter(r -> r.clientId().equals(patient.getUserId())).findFirst().orElseThrow();
        assertEquals(1, pat.noteCount());
        assertEquals(nextWeek, pat.nextSession());
    }

    @Test
    void adminsCanReadNotesAndEveryViewIsLogged() {
        notesService.save(therapist.getUserId(), session.getAppointmentId(), "Admin-visible note");

        List<NotedPatientDto> noted = adminService.patientsWithNotes(admin.getUserId());
        assertEquals(1, noted.size());
        assertEquals(1, noted.get(0).noteCount());

        PatientNotesDto read = adminService.readClinicalNotes(admin.getUserId(), patient.getUserId(), "Quality review");
        assertEquals("Admin-visible note", read.notes().get(0).content());
        adminService.readClinicalNotes(admin.getUserId(), patient.getUserId(), null);

        List<LogEntryDto> views = adminService.activity(admin.getUserId()).stream()
                .filter(l -> l.action().equals("ViewClinicalNotes")).toList();
        assertEquals(2, views.size());
        assertEquals("SESSION_NOTES", views.get(0).targetTable());
        assertEquals(patient.getUserId(), views.get(0).targetId());
        assertTrue(views.stream().anyMatch(l -> l.details().contains("Reason: Quality review")));
    }

    @Test
    void nonAdminsCantUseTheAdminNotesView() {
        for (User u : List.of(patient, therapist)) {
            assertThrows(ApiException.class, () -> adminService.readClinicalNotes(u.getUserId(), patient.getUserId(), null));
            assertThrows(ApiException.class, () -> adminService.patientsWithNotes(u.getUserId()));
        }
    }
}
