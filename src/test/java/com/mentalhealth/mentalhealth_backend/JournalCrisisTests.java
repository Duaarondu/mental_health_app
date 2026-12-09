package com.mentalhealth.mentalhealth_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.AuthRequests.RegisterRequest;
import com.mentalhealth.mentalhealth_backend.dto.CrisisDtos.AdminCrisisAlertDto;
import com.mentalhealth.mentalhealth_backend.dto.CrisisDtos.CrisisAlertDto;
import com.mentalhealth.mentalhealth_backend.dto.JournalDtos.JournalEntryDto;
import com.mentalhealth.mentalhealth_backend.model.Role;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.JournalEntryRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.service.AdminService;
import com.mentalhealth.mentalhealth_backend.service.ApiException;
import com.mentalhealth.mentalhealth_backend.service.AppointmentService;
import com.mentalhealth.mentalhealth_backend.service.AuthService;
import com.mentalhealth.mentalhealth_backend.service.CrisisService;
import com.mentalhealth.mentalhealth_backend.service.JournalService;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JournalCrisisTests {

    @Autowired JournalService journalService;
    @Autowired CrisisService crisisService;
    @Autowired AdminService adminService;
    @Autowired AuthService authService;
    @Autowired AppointmentService appointmentService;
    @Autowired UserRepository userRepository;
    @Autowired JournalEntryRepository journalRepository;
    @Autowired PasswordEncoder passwordEncoder;

    User patient;
    User therapist;
    User admin;

    @BeforeEach
    void setUp() {
        patient = authService.register(new RegisterRequest("jcpatient", "password123", "Pat", "Ient", "patient", null));
        therapist = authService.register(new RegisterRequest("jctherapist", "password123", "Terry", "Ther", "therapist", "Anxiety"));
        therapist.setIsVerified(true);
        therapist = userRepository.save(therapist);
        admin = new User();
        admin.setUsername("jcadmin");
        admin.setPasswordHash(passwordEncoder.encode("admin-password-123"));
        admin.setFirstName("Ada");
        admin.setLastName("Min");
        admin.setRole(Role.ADMIN);
        admin.setIsVerified(true);
        admin = userRepository.save(admin);
    }

    private void bookWithTherapist() {
        LocalDateTime nextWeek = LocalDateTime.now().plusDays(7).withHour(15).withMinute(0).withSecond(0).withNano(0);
        appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeek, 50);
    }

    @Test
    void anOrdinaryEntryIsNotFlagged() {
        bookWithTherapist();
        JournalEntryDto e = journalService.add(patient.getUserId(), 3, "Busy day at school, a bit tired but okay.");

        assertFalse(e.flagged());
        assertTrue(e.careTeamNotified().isEmpty());
        assertFalse(crisisService.isOpen(patient.getUserId()));
        assertTrue(crisisService.alertsFor(therapist.getUserId()).isEmpty());
    }

    @Test
    void aCrisisEntryIsFlaggedAndTheTherapistIsAlerted() {
        bookWithTherapist();
        JournalEntryDto e = journalService.add(patient.getUserId(), 1, "I don't see the point anymore. I want to die.");

        assertTrue(e.flagged());
        assertEquals(List.of("Dr. Ther"), e.careTeamNotified());
        assertTrue(journalRepository.findById(e.id()).orElseThrow().isFlaggedCrisis());

        List<CrisisAlertDto> alerts = crisisService.alertsFor(therapist.getUserId());
        assertEquals(1, alerts.size());
        assertEquals(CrisisService.SOURCE_JOURNAL, alerts.get(0).source());
        assertNotNull(alerts.get(0).raisedAt());
    }

    @Test
    void theEntryStaysEncryptedAndPrivateWhenFlagged() {
        JournalEntryDto e = journalService.add(patient.getUserId(), 1, "thinking about suicide tonight");
        String stored = journalRepository.findById(e.id()).orElseThrow().getEncryptedContent();
        assertTrue(stored.startsWith("v1:"));
        assertFalse(stored.contains("suicide"));
        // the alerts only say where the alert came from, never the text
        for (AdminCrisisAlertDto a : adminService.crisisAlerts(admin.getUserId())) {
            assertFalse(a.toString().contains("suicide"));
        }
    }

    @Test
    void patientsWithNoTherapistStillReachTheAdmins() {
        JournalEntryDto e = journalService.add(patient.getUserId(), 1, "I want to kill myself");

        assertTrue(e.flagged());
        assertTrue(e.careTeamNotified().isEmpty());
        List<AdminCrisisAlertDto> open = adminService.crisisAlerts(admin.getUserId());
        assertEquals(1, open.size());
        assertEquals(patient.getUserId(), open.get(0).clientId());
        assertEquals(CrisisService.SOURCE_JOURNAL, open.get(0).source());
        assertTrue(open.get(0).therapistNames().isEmpty());
    }

    @Test
    void aMoodCheckInIsNeverFlagged() {
        JournalEntryDto e = journalService.add(patient.getUserId(), 1, null);
        assertFalse(e.flagged());
        assertFalse(crisisService.isOpen(patient.getUserId()));
    }

    @Test
    void anAdminCanCloseTheAlertAndItIsLogged() {
        journalService.add(patient.getUserId(), 1, "I want to die");
        adminService.resolveCrisisAlert(admin.getUserId(), patient.getUserId(), "Called the patient, they are safe");

        assertFalse(crisisService.isOpen(patient.getUserId()));
        assertTrue(adminService.crisisAlerts(admin.getUserId()).isEmpty());
        assertTrue(adminService.activity(admin.getUserId()).stream()
                .anyMatch(l -> l.action().equals("ResolveCrisisAlert") && l.details().contains("they are safe")));
        // nothing left to close
        assertThrows(ApiException.class,
                () -> adminService.resolveCrisisAlert(admin.getUserId(), patient.getUserId(), null));
    }

    @Test
    void theTherapistClosingItClearsItForTheAdminsToo() {
        bookWithTherapist();
        journalService.add(patient.getUserId(), 1, "I want to die");
        crisisService.resolve(therapist.getUserId(), patient.getUserId());

        assertTrue(adminService.crisisAlerts(admin.getUserId()).isEmpty());
    }

    @Test
    void theCrisisButtonIsStillMarkedAsTheButton() {
        bookWithTherapist();
        crisisService.raiseAlert(patient.getUserId());
        assertEquals(CrisisService.SOURCE_BUTTON, crisisService.alertsFor(therapist.getUserId()).get(0).source());
    }

    @Test
    void theReportCountsFlaggedJournalEntries() {
        journalService.add(patient.getUserId(), 1, "I want to die");
        journalService.add(patient.getUserId(), 4, "Feeling better after a walk");
        assertEquals(1, adminService.summary(admin.getUserId()).journalCrisisFlagsLast7Days());
    }
}
